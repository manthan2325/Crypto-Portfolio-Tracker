package com.example.cryptotracker.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.example.cryptotracker.model.Account;
import com.example.cryptotracker.model.Alert;
import com.example.cryptotracker.model.Price;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;

public final class ApiTypes {
    public static final String COIN_SYMBOL = "[A-Za-z0-9]{2,12}";

    public static final int AMOUNT_INTEGER_DIGITS = 9;
    public static final int AMOUNT_FRACTION_DIGITS = 8;

    private ApiTypes() {}

    public record Register(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 8, max = 72) String password) {}

    public record ProfileUpdate(@Size(max = 100) String name, @Email @Size(max = 254) String email) {}

    public record Profile(String id, String name, String email, Instant createdAt) {
        public static Profile from(Account account) {
            return new Profile(account.id(), account.name(), account.email(), account.createdAt());
        }
    }

    public record CoinInput(
            @NotBlank @Pattern(regexp = COIN_SYMBOL) String symbol,
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 50) String category) {}

    public record CoinUpdate(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 50) String category) {}

    public record HoldingInput(
            @NotBlank @Pattern(regexp = COIN_SYMBOL) String coinId,
            @NotNull @DecimalMin("0.00000001") @Digits(integer = AMOUNT_INTEGER_DIGITS, fraction = AMOUNT_FRACTION_DIGITS) BigDecimal quantity,
            @NotNull @DecimalMin("0.00000001") @Digits(integer = AMOUNT_INTEGER_DIGITS, fraction = AMOUNT_FRACTION_DIGITS) BigDecimal buyPrice,
            @NotNull LocalDate buyDate) {}

    public record HoldingUpdate(
            @DecimalMin("0.00000001") @Digits(integer = AMOUNT_INTEGER_DIGITS, fraction = AMOUNT_FRACTION_DIGITS) BigDecimal quantity,
            @DecimalMin("0.00000001") @Digits(integer = AMOUNT_INTEGER_DIGITS, fraction = AMOUNT_FRACTION_DIGITS) BigDecimal buyPrice) {}

    public record HoldingValue(
            String id, String userId, String coinId, BigDecimal quantity, BigDecimal buyPrice, LocalDate buyDate,
            BigDecimal invested, BigDecimal currentPrice, LocalDate priceDate, BigDecimal currentValue,
            BigDecimal gainLoss, BigDecimal gainLossPercent) {}

    public record PriceValue(String coinId, BigDecimal price, LocalDate date) {
        public static PriceValue from(Price price) {
            return new PriceValue(price.coinId(), price.price(), price.date());
        }
    }

    public record Portfolio(
            String userId, String currency, long holdingCount, long pricedHoldingCount, long unpricedHoldingCount,
            BigDecimal totalInvested, BigDecimal pricedInvested, BigDecimal currentValue,
            BigDecimal gainLoss, BigDecimal gainLossPercent) {}

    public record AlertInput(
            @NotBlank @Pattern(regexp = COIN_SYMBOL) String coinId,
            @NotNull @DecimalMin("0.00000001") @Digits(integer = AMOUNT_INTEGER_DIGITS, fraction = AMOUNT_FRACTION_DIGITS) BigDecimal targetPrice,
            @NotNull Alert.Condition condition) {}

    public record AlertValue(
            String id, String userId, String coinId, BigDecimal targetPrice, Alert.Condition condition,
            Alert.Status status, Instant triggeredAt) {

        public static AlertValue from(Alert alert) {
            return new AlertValue(alert.id(), alert.userId(), alert.coinId(), alert.targetPrice(),
                    alert.condition(), alert.status(), alert.triggeredAt());
        }
    }

    public record AlertCheck(long checked, long triggered) {}

    public record PageResult<T>(List<T> items, int page, int size, long totalItems, int totalPages) {
        public static <T> PageResult<T> from(Page<T> page) {
            return new PageResult<>(page.getContent(), page.getNumber(), page.getSize(),
                    page.getTotalElements(), page.getTotalPages());
        }
    }
}
