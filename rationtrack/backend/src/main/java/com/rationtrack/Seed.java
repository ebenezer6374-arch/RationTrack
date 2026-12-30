package com.rationtrack;

import java.math.BigDecimal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first officer from ADMIN_PASSWORD, and optional demo accounts. */
@Component
public class Seed implements CommandLineRunner {
    private final UserRepo users; private final ShopRepo shops; private final ItemRepo items; private final StockRepo stocks;
    private final PasswordEncoder passwords;
    @Value("${app.admin-password}") String adminPassword;
    @Value("${app.demo-data}") boolean demo;

    Seed(UserRepo users, ShopRepo shops, ItemRepo items, StockRepo stocks, PasswordEncoder passwords) {
        this.users = users; this.shops = shops; this.items = items; this.stocks = stocks; this.passwords = passwords;
    }

    public void run(String... args) {
        if (!adminPassword.isBlank()) add("officer", adminPassword, "District Officer", Role.OFFICER, null);
        if (!demo || shops.existsByCode("DEMO01")) return;
        Shop s = new Shop(); s.code = "DEMO01"; s.name = "Demo Fair Price Shop"; s.area = "Chennai";
        shops.save(s);
        for (Item i : items.findAll()) {
            Stock st = new Stock(); st.shop = s; st.item = i; st.quantity = BigDecimal.valueOf(100); stocks.save(st);
        }
        add("shopkeeper", "demo-pass-123", "Demo Shopkeeper", Role.SHOPKEEPER, s);
        add("card1001", "demo-pass-123", "Demo Cardholder", Role.CARDHOLDER, s);
    }

    private void add(String username, String password, String name, Role role, Shop shop) {
        if (users.existsByUsername(username)) return;
        AppUser u = new AppUser();
        u.username = username; u.passwordHash = passwords.encode(password); u.fullName = name; u.role = role; u.shop = shop;
        users.save(u);
    }
}
