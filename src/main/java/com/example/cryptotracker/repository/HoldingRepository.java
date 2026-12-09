package com.example.cryptotracker.repository;

import java.util.Optional;

import com.example.cryptotracker.model.Holding;
import org.bson.types.Decimal128;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

public interface HoldingRepository extends MongoRepository<Holding, String> {
    Page<Holding> findByUserId(String userId, Pageable page);

    @Query("{ 'userId': ?0, 'quantity': { '$gt': ?1 } }")
    Page<Holding> findByUserIdAndQuantityAbove(String userId, Decimal128 quantity, Pageable page);

    Optional<Holding> findByIdAndUserId(String id, String userId);
    boolean existsByCoinId(String coinId);
}
