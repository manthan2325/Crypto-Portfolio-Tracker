package com.example.cryptotracker.repository;

import java.time.LocalDate;
import java.util.Optional;

import com.example.cryptotracker.model.Price;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

public interface PriceRepository extends MongoRepository<Price, String> {
    Optional<Price> findFirstByCoinIdOrderByDateDesc(String coinId);
    @Query("{ 'coinId': ?0, 'date': { '$gte': ?1, '$lte': ?2 } }")
    Page<Price> findHistory(String coinId, LocalDate from, LocalDate to, Pageable page);
}
