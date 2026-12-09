package com.example.cryptotracker.repository;

import java.util.Optional;
import java.util.stream.Stream;

import com.example.cryptotracker.model.Alert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AlertRepository extends MongoRepository<Alert, String> {
    Page<Alert> findByUserId(String userId, Pageable page);
    Optional<Alert> findByIdAndUserId(String id, String userId);
    Stream<Alert> findByStatus(Alert.Status status);
    boolean existsByCoinId(String coinId);
}
