package com.example.cryptotracker.controller;

import java.net.URI;

import com.example.cryptotracker.config.AccountPrincipal;
import com.example.cryptotracker.dto.ApiTypes.AlertCheck;
import com.example.cryptotracker.dto.ApiTypes.AlertInput;
import com.example.cryptotracker.dto.ApiTypes.AlertValue;
import com.example.cryptotracker.dto.ApiTypes.PageResult;
import com.example.cryptotracker.service.AlertService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/alerts")
public class AlertController {
    private final AlertService alerts;

    public AlertController(AlertService alerts) {
        this.alerts = alerts;
    }

    @PostMapping
    ResponseEntity<AlertValue> create(@Valid @RequestBody AlertInput input,
                                      @AuthenticationPrincipal AccountPrincipal principal) {
        AlertValue alert = alerts.create(principal.id(), input);
        return ResponseEntity.created(URI.create("/alerts/" + alert.id())).body(alert);
    }

    @GetMapping
    PageResult<AlertValue> list(@RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "20") int size,
                                @AuthenticationPrincipal AccountPrincipal principal) {
        return alerts.list(principal.id(), Pagination.of(page, size, Sort.by("id")));
    }

    @GetMapping("/{id}")
    AlertValue get(@PathVariable String id, @AuthenticationPrincipal AccountPrincipal principal) {
        return alerts.get(id, principal.id());
    }

    @PutMapping("/{id}")
    AlertValue update(@PathVariable String id, @Valid @RequestBody AlertInput input,
                      @AuthenticationPrincipal AccountPrincipal principal) {
        return alerts.update(id, principal.id(), input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @AuthenticationPrincipal AccountPrincipal principal) {
        alerts.delete(id, principal.id());
    }

    @PostMapping("/check")
    AlertCheck check() {
        return alerts.check();
    }
}
