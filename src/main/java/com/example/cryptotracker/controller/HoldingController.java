package com.example.cryptotracker.controller;

import java.math.BigDecimal;
import java.net.URI;

import com.example.cryptotracker.config.AccountPrincipal;
import com.example.cryptotracker.dto.ApiTypes.HoldingInput;
import com.example.cryptotracker.dto.ApiTypes.HoldingUpdate;
import com.example.cryptotracker.dto.ApiTypes.HoldingValue;
import com.example.cryptotracker.dto.ApiTypes.PageResult;
import com.example.cryptotracker.dto.ApiTypes.Portfolio;
import com.example.cryptotracker.service.AccountService;
import com.example.cryptotracker.service.HoldingService;
import com.example.cryptotracker.service.ValuationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
public class HoldingController {
    private final HoldingService holdings;
    private final ValuationService valuation;

    public HoldingController(HoldingService holdings, ValuationService valuation) {
        this.holdings = holdings;
        this.valuation = valuation;
    }

    @PostMapping("/users/{userId}/holdings")
    ResponseEntity<HoldingValue> create(@PathVariable String userId, @Valid @RequestBody HoldingInput input,
                                        @AuthenticationPrincipal AccountPrincipal principal) {
        AccountService.requireOwner(userId, principal.id());
        HoldingValue holding = holdings.create(userId, input);
        return ResponseEntity.created(URI.create("/holdings/" + holding.id())).body(holding);
    }

    @GetMapping("/users/{userId}/holdings")
    PageResult<HoldingValue> list(@PathVariable String userId, @RequestParam(required = false) BigDecimal minQuantity,
                                  @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "20") int size,
                                  @AuthenticationPrincipal AccountPrincipal principal) {
        AccountService.requireOwner(userId, principal.id());
        return holdings.list(userId, minQuantity,
                Pagination.of(page, size, Sort.by(Sort.Order.desc("buyDate"), Sort.Order.asc("id"))));
    }

    @GetMapping("/holdings/{id}")
    HoldingValue get(@PathVariable String id, @AuthenticationPrincipal AccountPrincipal principal) {
        return holdings.get(id, principal.id());
    }

    @PutMapping("/holdings/{id}")
    HoldingValue update(@PathVariable String id, @Valid @RequestBody HoldingUpdate input,
                        @AuthenticationPrincipal AccountPrincipal principal) {
        return holdings.update(id, principal.id(), input);
    }

    @DeleteMapping("/holdings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @AuthenticationPrincipal AccountPrincipal principal) {
        holdings.delete(id, principal.id());
    }

    @GetMapping("/users/{userId}/portfolio/summary")
    Portfolio summary(@PathVariable String userId, @AuthenticationPrincipal AccountPrincipal principal) {
        AccountService.requireOwner(userId, principal.id());
        return valuation.summarize(userId);
    }
}
