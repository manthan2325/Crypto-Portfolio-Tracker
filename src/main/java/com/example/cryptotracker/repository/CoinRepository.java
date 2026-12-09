package com.example.cryptotracker.repository;

import com.example.cryptotracker.model.Coin;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface CoinRepository extends MongoRepository<Coin, String> {}
