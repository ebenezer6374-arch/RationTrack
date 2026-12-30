package com.rationtrack;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RationService {
    private final StockRepo stocks;
    private final TxnRepo txns;
    private final ComplaintRepo complaints;

    RationService(StockRepo stocks, TxnRepo txns, ComplaintRepo complaints) {
        this.stocks = stocks; this.txns = txns; this.complaints = complaints;
    }

    static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }

    static Instant monthStart() {
        return LocalDate.now(ZoneId.of("Asia/Kolkata")).withDayOfMonth(1).atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant();
    }

    @Transactional
    public RationTxn issue(AppUser keeper, AppUser holder, Item item, BigDecimal qty) {
        if (holder.role != Role.CARDHOLDER || !holder.shop.id.equals(keeper.shop.id)) throw bad("This card does not belong to your shop");
        // Lock first, then check quota, so two requests cannot both pass the check
        Stock stock = stocks.findByShopAndItem(keeper.shop, item).orElseThrow(() -> bad("No stock for " + item.name));
        BigDecimal left = item.monthlyQuota.subtract(txns.usedSince(holder, item, monthStart()));
        if (qty.compareTo(left) > 0) throw bad("Exceeds monthly quota. Remaining: " + left + " " + item.unit);
        if (qty.compareTo(stock.quantity) > 0) throw bad("Not enough stock. Available: " + stock.quantity + " " + item.unit);
        stock.quantity = stock.quantity.subtract(qty);
        RationTxn t = new RationTxn();
        t.cardholder = holder; t.shop = keeper.shop; t.item = item; t.quantity = qty; t.issuedBy = keeper;
        return txns.save(t);
    }

    /** Runs at startup and every minute, so overdue items are caught after a free host wakes up. */
    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void escalateOverdue() {
        complaints.findByStatusInAndDueAtBefore(List.of(Status.OPEN, Status.IN_PROGRESS), Instant.now())
            .forEach(c -> c.status = Status.ESCALATED);
    }
}
