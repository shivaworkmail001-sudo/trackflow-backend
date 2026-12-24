package com.trackflow;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductImportTest extends ProductSupport {

    Map<String, String> row(String sku, String name, String rate, LocalDate from, LocalDate to) {
        return Map.of("sku", sku, "name", name, "unit", "kg", "rate", rate == null ? "" : rate,
                "validFrom", from == null ? "" : from.toString(), "validTo", to == null ? "" : to.toString());
    }

    ResultActions importRows(List<Map<String, String>> rows, boolean dryRun) throws Exception {
        return mvc.perform(post("/api/products/import").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("rows", rows, "dryRun", dryRun))));
    }

    @Test
    void dryRunReportsCountsAndSavesNothing() throws Exception {
        importRows(List.of(row("IMP-1", "Sugar", "50.00", today(), today().plusDays(30)),
                row("IMP-2", "Salt", null, null, null)), true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.dryRun").value(true))
                .andExpect(jsonPath("$.productsCreated").value(2))
                .andExpect(jsonPath("$.ratesAdded").value(1));
        assertEquals(0, products.count());
    }

    @Test
    void realRunCreatesProductsAndRates() throws Exception {
        importRows(List.of(row("IMP-1", "Sugar", "50.00", today(), today().plusDays(30)),
                row("IMP-1", "Sugar", "55", today().plusDays(31), today().plusDays(60))), false)
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.productsCreated").value(1))
                .andExpect(jsonPath("$.ratesAdded").value(2));
        assertEquals(1, products.count());
        assertEquals(2, rateSheets.count());
    }

    @Test
    void existingSkuIsUpdatedAndGetsAnExtraRate() throws Exception {
        product("IMP-3", "10.00", today(), today().plusDays(10));
        importRows(List.of(row("imp-3", "Renamed", "11.00", today().plusDays(11), today().plusDays(20))), false)
                .andExpect(jsonPath("$.productsCreated").value(0))
                .andExpect(jsonPath("$.productsUpdated").value(1))
                .andExpect(jsonPath("$.ratesAdded").value(1));
        assertEquals("Renamed", products.findBySkuIn(List.of("IMP-3")).get(0).getName());
    }

    @Test
    void anyBadRowSavesNothingAndEachProblemNamesItsRow() throws Exception {
        product("IMP-4", "10.00", today(), today().plusDays(10));
        importRows(List.of(
                row("GOOD-1", "Good", "5.00", today(), today().plusDays(5)),
                row("", "No sku", null, null, null),
                row("BAD-2", "Bad rate", "abc", today(), today().plusDays(5)),
                row("IMP-4", "Overlaps saved", "9.00", today().plusDays(5), today().plusDays(15)),
                row("TWO-1", "Two", "1.00", today(), today().plusDays(10)),
                row("TWO-1", "Two", "2.00", today().plusDays(10), today().plusDays(12)),
                row("OLD-1", "Old", "1.00", today().minusDays(9), today().minusDays(1)),
                row("NAME-1", "One", null, null, null),
                row("NAME-1", "Other", null, null, null)), false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.productsCreated").value(0))
                .andExpect(jsonPath("$.errorCount").value(6))
                .andExpect(jsonPath("$.errors[0].row").value(2))
                .andExpect(jsonPath("$.errors[0].field").value("sku"))
                .andExpect(jsonPath("$.errors[1].row").value(3))
                .andExpect(jsonPath("$.errors[2].row").value(4))
                .andExpect(jsonPath("$.errors[3].row").value(6))
                .andExpect(jsonPath("$.errors[4].row").value(7))
                .andExpect(jsonPath("$.errors[5].row").value(9));
        assertEquals(1, products.count());
        assertEquals(1, rateSheets.count());
    }

    @Test
    void refusesEmptyFilesAndDrivers() throws Exception {
        importRows(List.of(), false).andExpect(status().isBadRequest());
        mvc.perform(post("/api/products/import").header("Authorization", bearer(driver))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("rows", List.of(row("A1", "A", null, null, null))))))
                .andExpect(status().isForbidden());
    }
}
