package com.trackflow.service;

import com.trackflow.dto.ImportRequest;
import com.trackflow.dto.ImportResponse;
import com.trackflow.dto.ImportResponse.RowError;
import com.trackflow.dto.ImportRow;
import com.trackflow.entity.Product;
import com.trackflow.entity.RateSheet;
import com.trackflow.repository.ProductRepository;
import com.trackflow.repository.RateSheetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Bulk import of products and, optionally, their rates. All or nothing: every row is checked first, and nothing
 * is saved if any row has a problem. A SKU that exists is updated; a new SKU is created. Rates are always added.
 */
@Service
@Transactional
public class ProductImportService {

    private static final Pattern SKU = Pattern.compile("[A-Za-z0-9._-]{2,40}");
    private static final BigDecimal MAX_RATE = new BigDecimal("9999999.99");
    private static final int MAX_REPORTED_ERRORS = 100;

    private final ProductRepository products;
    private final RateSheetRepository rates;
    private final RateSheetService rateService;

    public ProductImportService(ProductRepository products, RateSheetRepository rates, RateSheetService rateService) {
        this.products = products;
        this.rates = rates;
        this.rateService = rateService;
    }

    /** A rate that is going to be added, with the row it came from. */
    private record NewRate(int row, BigDecimal rate, LocalDate from, LocalDate to) {
    }

    /** What the file says about one SKU. */
    private static final class Draft {
        final int firstRow;
        final String name;
        final String description;
        final String unit;
        final List<NewRate> newRates = new ArrayList<>();

        Draft(int firstRow, String name, String description, String unit) {
            this.firstRow = firstRow;
            this.name = name;
            this.description = description;
            this.unit = unit;
        }
    }

    public ImportResponse importProducts(ImportRequest request, Long userId) {
        boolean dryRun = Boolean.TRUE.equals(request.dryRun());
        List<ImportRow> rows = request.rows();
        List<RowError> errors = new ArrayList<>();
        int errorCount = 0;

        Map<String, Draft> drafts = new LinkedHashMap<>();
        Map<String, List<NewRate>> rateRows = new LinkedHashMap<>();

        // First pass: every row on its own.
        for (int i = 0; i < rows.size(); i++) {
            int rowNumber = i + 1;
            List<RowError> rowErrors = new ArrayList<>();
            ImportRow row = rows.get(i);

            String sku = text(row.sku());
            if (sku.isEmpty()) {
                rowErrors.add(new RowError(rowNumber, "sku", "is required"));
            } else if (!SKU.matcher(sku).matches()) {
                rowErrors.add(new RowError(rowNumber, "sku", "must be 2 to 40 letters, digits, '.', '_' or '-'"));
            }
            String name = text(row.name());
            if (name.isEmpty()) {
                rowErrors.add(new RowError(rowNumber, "name", "is required"));
            } else if (name.length() > 150) {
                rowErrors.add(new RowError(rowNumber, "name", "must be at most 150 characters"));
            }
            String description = text(row.description());
            if (description.length() > 500) {
                rowErrors.add(new RowError(rowNumber, "description", "must be at most 500 characters"));
            }
            String unit = text(row.unit());
            if (unit.length() > 20) {
                rowErrors.add(new RowError(rowNumber, "unit", "must be at most 20 characters"));
            }

            NewRate rate = parseRate(rowNumber, row, rowErrors);

            if (rowErrors.isEmpty()) {
                String key = ProductService.normalizeSku(sku);
                Draft draft = drafts.get(key);
                if (draft == null) {
                    drafts.put(key, new Draft(rowNumber, name, ProductService.blankToNull(description),
                            ProductService.unitOrDefault(unit)));
                } else if (!draft.name.equals(name)) {
                    rowErrors.add(new RowError(rowNumber, "name",
                            "differs from row " + draft.firstRow + ", which has the same SKU"));
                }
                if (rowErrors.isEmpty() && rate != null) {
                    rateRows.computeIfAbsent(key, k -> new ArrayList<>()).add(rate);
                }
            }
            errorCount += rowErrors.size();
            addErrors(errors, rowErrors);
        }

        // Second pass: rates against each other and against the rates already saved.
        Map<String, Product> existing = new HashMap<>();
        for (Product p : products.findBySkuIn(drafts.keySet())) {
            existing.put(p.getSku(), p);
        }
        Map<Long, List<RateSheet>> saved = new HashMap<>();
        if (!existing.isEmpty()) {
            List<Long> ids = existing.values().stream().map(Product::getId).toList();
            for (RateSheet r : rates.findAllForProducts(ids)) {
                saved.computeIfAbsent(r.getProduct().getId(), k -> new ArrayList<>()).add(r);
            }
        }
        for (Map.Entry<String, List<NewRate>> entry : rateRows.entrySet()) {
            Product product = existing.get(entry.getKey());
            List<NewRate> accepted = new ArrayList<>();
            for (NewRate rate : entry.getValue()) {
                String clash = null;
                if (product != null) {
                    for (RateSheet r : saved.getOrDefault(product.getId(), List.of())) {
                        if (!r.getValidFrom().isAfter(rate.to()) && !r.getValidTo().isBefore(rate.from())) {
                            clash = "overlaps the saved rate valid from " + r.getValidFrom() + " to " + r.getValidTo();
                            break;
                        }
                    }
                }
                for (NewRate other : accepted) {
                    if (clash == null && !other.from().isAfter(rate.to()) && !other.to().isBefore(rate.from())) {
                        clash = "overlaps the rate in row " + other.row() + " for the same SKU";
                    }
                }
                if (clash != null) {
                    errorCount++;
                    addErrors(errors, List.of(new RowError(rate.row(), "validFrom", clash)));
                } else {
                    accepted.add(rate);
                    drafts.get(entry.getKey()).newRates.add(rate);
                }
            }
        }
        errors.sort(Comparator.comparingInt(RowError::row));

        boolean valid = errorCount == 0;
        int created = 0;
        int updated = 0;
        int ratesAdded = 0;
        for (Map.Entry<String, Draft> entry : drafts.entrySet()) {
            if (existing.containsKey(entry.getKey())) updated++;
            else created++;
            ratesAdded += entry.getValue().newRates.size();
        }

        if (valid && !dryRun) {
            save(drafts, existing, userId);
        }
        return new ImportResponse(dryRun, valid, rows.size(), valid ? created : 0, valid ? updated : 0,
                valid ? ratesAdded : 0, errorCount, errors);
    }

    private void save(Map<String, Draft> drafts, Map<String, Product> existing, Long userId) {
        for (Map.Entry<String, Draft> entry : drafts.entrySet()) {
            Draft draft = entry.getValue();
            Product product = existing.get(entry.getKey());
            if (product == null) {
                product = products.save(new Product(entry.getKey(), draft.name, draft.description, draft.unit));
            } else {
                product.update(draft.name, draft.description != null ? draft.description : product.getDescription(),
                        draft.unit, product.isActive());
            }
            for (NewRate rate : draft.newRates) {
                rateService.addTo(product, rate.rate(), rate.from(), rate.to(), userId);
            }
        }
    }

    private NewRate parseRate(int rowNumber, ImportRow row, List<RowError> errors) {
        String rate = text(row.rate());
        String from = text(row.validFrom());
        String to = text(row.validTo());
        if (rate.isEmpty() && from.isEmpty() && to.isEmpty()) return null;

        int before = errors.size();
        BigDecimal amount = null;
        if (rate.isEmpty()) {
            errors.add(new RowError(rowNumber, "rate", "is required when dates are given"));
        } else {
            try {
                amount = new BigDecimal(rate);
                if (amount.signum() < 0 || amount.compareTo(MAX_RATE) > 0) {
                    errors.add(new RowError(rowNumber, "rate", "must be between 0 and 9999999.99"));
                } else if (amount.stripTrailingZeros().scale() > 2) {
                    errors.add(new RowError(rowNumber, "rate", "must have at most 2 decimal places"));
                }
            } catch (NumberFormatException e) {
                errors.add(new RowError(rowNumber, "rate", "is not a number"));
            }
        }
        LocalDate validFrom = date(rowNumber, "validFrom", from, errors);
        LocalDate validTo = date(rowNumber, "validTo", to, errors);
        if (validFrom != null && validTo != null) {
            if (validTo.isBefore(validFrom)) {
                errors.add(new RowError(rowNumber, "validTo", "must be on or after the start date"));
            } else if (validTo.isBefore(rateService.today())) {
                errors.add(new RowError(rowNumber, "validTo", "must not be in the past"));
            }
        }
        if (errors.size() > before) return null;
        return new NewRate(rowNumber, amount.setScale(2, RoundingMode.UNNECESSARY), validFrom, validTo);
    }

    private static LocalDate date(int row, String field, String value, List<RowError> errors) {
        if (value.isEmpty()) {
            errors.add(new RowError(row, field, "is required with the rate"));
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            errors.add(new RowError(row, field, "must be a date like 2026-12-31"));
            return null;
        }
    }

    private static void addErrors(List<RowError> into, List<RowError> more) {
        for (RowError error : more) {
            if (into.size() < MAX_REPORTED_ERRORS) into.add(error);
        }
    }

    private static String text(String value) {
        return value == null ? "" : value.trim();
    }
}
