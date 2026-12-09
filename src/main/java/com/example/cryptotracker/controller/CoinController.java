package com.example.cryptotracker.controller;

import java.net.URI;
import java.time.LocalDate;

import com.example.cryptotracker.dto.ApiTypes.CoinInput;
import com.example.cryptotracker.dto.ApiTypes.CoinUpdate;
import com.example.cryptotracker.dto.ApiTypes.PageResult;
import com.example.cryptotracker.dto.ApiTypes.PriceValue;
import com.example.cryptotracker.model.Coin;
import com.example.cryptotracker.service.CoinsAndPrices;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CoinController {
    private final CoinsAndPrices coins;

    public CoinController(CoinsAndPrices coins) {
        this.coins = coins;
    }

    @GetMapping("/coins")
    PageResult<Coin> list(@RequestParam(defaultValue = "0") int page,
                          @RequestParam(defaultValue = "20") int size) {
        return coins.list(Pagination.of(page, size, Sort.by("id")));
    }

    @PostMapping("/coins")
    ResponseEntity<Coin> create(@Valid @RequestBody CoinInput input) {
        Coin coin = coins.create(input);
        return ResponseEntity.created(URI.create("/coins/" + coin.id())).body(coin);
    }

    @GetMapping("/coins/{id}")
    Coin get(@PathVariable String id) {
        return coins.get(id);
    }

    @PutMapping("/coins/{id}")
    Coin update(@PathVariable String id, @Valid @RequestBody CoinUpdate input) {
        return coins.update(id, input);
    }

    @DeleteMapping("/coins/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id) {
        coins.delete(id);
    }

    @GetMapping("/prices/{coinId}/latest")
    PriceValue latest(@PathVariable String coinId) {
        return coins.latest(coinId);
    }

    @GetMapping("/prices/{coinId}")
    PageResult<PriceValue> history(@PathVariable String coinId,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return coins.history(coinId, from, to, Pagination.of(page, size, Sort.by(Sort.Direction.DESC, "date")));
    }
}
