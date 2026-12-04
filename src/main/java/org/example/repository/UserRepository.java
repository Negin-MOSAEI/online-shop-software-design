package org.example.repository;

import org.example.model.entity.User;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository {

    void save(User user);

    Optional<User> findById(String id);

    List<User> findByIds(Collection<String> ids);

    Optional<User> findByEmail(String email);

    Optional<User> findByPhoneNumber(String phoneNumber);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumber(String phoneNumber);

    List<User> findAll();

    void update(User user);

    void deleteById(String id);
}
