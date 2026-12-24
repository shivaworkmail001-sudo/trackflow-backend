package com.trackflow.repository;

import com.trackflow.entity.Role;
import com.trackflow.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    List<User> findByRoleOrderByFullName(Role role);
}
