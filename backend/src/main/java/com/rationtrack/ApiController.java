package com.rationtrack;

import static com.rationtrack.RationService.bad;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ApiController {
    record Login(@NotBlank String username, @NotBlank String password) {}
    record Session(String token, AppUser user) {}
    record NewShop(@NotBlank @Size(max = 20) String code, @NotBlank @Size(max = 100) String name, @NotBlank @Size(max = 100) String area) {}
    record NewUser(@NotBlank @Size(max = 50) String username, @NotBlank @Size(min = 8, max = 72) String password,
                   @NotBlank @Size(max = 100) String fullName, @NotNull Role role, @NotNull Long shopId) {}
    record StockAdd(@NotNull Long shopId, @NotNull Long itemId, @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal quantity) {}
    record Issue(@NotNull Long cardholderId, @NotNull Long itemId, @NotNull @Positive @Digits(integer = 6, fraction = 2) BigDecimal quantity) {}
    record Quota(Item item, BigDecimal used, BigDecimal remaining, BigDecimal shopStock) {}
    record NewComplaint(@NotBlank @Size(max = 150) String subject, @NotBlank @Size(max = 1000) String description) {}
    record Update(@NotNull Status status, @Size(max = 500) String note) {}
    record ShopStats(Shop shop, long openComplaints, long escalated, List<String> lowStock) {}

    private final UserRepo users; private final ShopRepo shops; private final ItemRepo items; private final StockRepo stocks;
    private final TxnRepo txns; private final ComplaintRepo complaints; private final RationService service;
    private final PasswordEncoder passwords; private final JwtEncoder jwt; private final long slaHours;

    ApiController(UserRepo users, ShopRepo shops, ItemRepo items, StockRepo stocks, TxnRepo txns, ComplaintRepo complaints,
                  RationService service, PasswordEncoder passwords, JwtEncoder jwt, @Value("${app.sla-hours}") long slaHours) {
        this.users = users; this.shops = shops; this.items = items; this.stocks = stocks; this.txns = txns;
        this.complaints = complaints; this.service = service; this.passwords = passwords; this.jwt = jwt; this.slaHours = slaHours;
    }

    /** Loads the caller from the DB (so the role is never trusted from the client) and checks it. */
    private AppUser me(Jwt token, Role... allowed) {
        AppUser u = users.findByUsername(token.getSubject()).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (allowed.length > 0 && !List.of(allowed).contains(u.role)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed");
        return u;
    }

    @PostMapping("/login")
    Session login(@Valid @RequestBody Login in) {
        AppUser u = users.findByUsername(in.username()).filter(x -> passwords.matches(in.password(), x.passwordHash))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong username or password"));
        var claims = JwtClaimsSet.builder().subject(u.username).issuedAt(Instant.now()).expiresAt(Instant.now().plus(Duration.ofHours(8))).build();
        return new Session(jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue(), u);
    }

    @GetMapping("/items") List<Item> items() { return items.findAll(); }

    @GetMapping("/shops") List<Shop> shops(@AuthenticationPrincipal Jwt t) {
        AppUser u = me(t);
        return u.role == Role.OFFICER ? shops.findAll() : List.of(u.shop);
    }

    @PostMapping("/shops") Shop addShop(@AuthenticationPrincipal Jwt t, @Valid @RequestBody NewShop in) {
        me(t, Role.OFFICER);
        if (shops.existsByCode(in.code())) throw bad("Shop code already exists");
        Shop s = new Shop(); s.code = in.code(); s.name = in.name(); s.area = in.area();
        return shops.save(s);
    }

    @PostMapping("/users") AppUser addUser(@AuthenticationPrincipal Jwt t, @Valid @RequestBody NewUser in) {
        me(t, Role.OFFICER);
        if (in.role() == Role.OFFICER) throw bad("Officers cannot be created here");
        if (users.existsByUsername(in.username())) throw bad("Username already exists");
        AppUser u = new AppUser();
        u.username = in.username(); u.passwordHash = passwords.encode(in.password()); u.fullName = in.fullName(); u.role = in.role();
        u.shop = shops.findById(in.shopId()).orElseThrow(() -> bad("Unknown shop"));
        return users.save(u);
    }

    @PostMapping("/stock") @Transactional Stock addStock(@AuthenticationPrincipal Jwt t, @Valid @RequestBody StockAdd in) {
        AppUser u = me(t, Role.OFFICER, Role.SHOPKEEPER);
        if (u.role == Role.SHOPKEEPER && !u.shop.id.equals(in.shopId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your shop");
        Shop shop = shops.findById(in.shopId()).orElseThrow(() -> bad("Unknown shop"));
        Item item = items.findById(in.itemId()).orElseThrow(() -> bad("Unknown item"));
        Stock s = stocks.findByShopAndItem(shop, item).orElseGet(() -> {
            Stock n = new Stock(); n.shop = shop; n.item = item; n.quantity = BigDecimal.ZERO; return n;
        });
        s.quantity = s.quantity.add(in.quantity());
        return stocks.save(s);
    }

    @GetMapping("/stock") @Transactional List<Stock> stock(@AuthenticationPrincipal Jwt t) {
        AppUser u = me(t, Role.SHOPKEEPER);
        return stocks.findByShopOrderByItemId(u.shop);
    }

    @GetMapping("/cardholders") List<AppUser> cardholders(@AuthenticationPrincipal Jwt t) {
        return users.findByRoleAndShopOrderByFullName(Role.CARDHOLDER, me(t, Role.SHOPKEEPER).shop);
    }

    @GetMapping("/quota") @Transactional List<Quota> quota(@AuthenticationPrincipal Jwt t, @RequestParam(required = false) Long cardholderId) {
        AppUser u = me(t, Role.CARDHOLDER, Role.SHOPKEEPER);
        AppUser holder = u;
        if (u.role == Role.SHOPKEEPER) {
            holder = users.findById(Objects.requireNonNullElse(cardholderId, -1L))
                .filter(h -> h.role == Role.CARDHOLDER && h.shop.id.equals(u.shop.id)).orElseThrow(() -> bad("Unknown card for your shop"));
        }
        Map<Long, BigDecimal> available = new HashMap<>();
        stocks.findByShopOrderByItemId(holder.shop).forEach(s -> available.put(s.item.id, s.quantity));
        AppUser h = holder;
        return items.findAll().stream().map(i -> {
            BigDecimal used = txns.usedSince(h, i, RationService.monthStart());
            return new Quota(i, used, i.monthlyQuota.subtract(used).max(BigDecimal.ZERO), available.getOrDefault(i.id, BigDecimal.ZERO));
        }).toList();
    }

    @PostMapping("/issue") RationTxn issue(@AuthenticationPrincipal Jwt t, @Valid @RequestBody Issue in) {
        AppUser keeper = me(t, Role.SHOPKEEPER);
        return service.issue(keeper, users.findById(in.cardholderId()).orElseThrow(() -> bad("Unknown card")),
            items.findById(in.itemId()).orElseThrow(() -> bad("Unknown item")), in.quantity());
    }

    @GetMapping("/transactions") List<RationTxn> transactions(@AuthenticationPrincipal Jwt t) {
        AppUser u = me(t, Role.CARDHOLDER, Role.SHOPKEEPER);
        return u.role == Role.CARDHOLDER ? txns.findTop50ByCardholderOrderByCreatedAtDesc(u) : txns.findTop50ByShopOrderByCreatedAtDesc(u.shop);
    }

    @GetMapping("/complaints") List<Complaint> list(@AuthenticationPrincipal Jwt t) {
        AppUser u = me(t);
        return switch (u.role) {
            case OFFICER -> complaints.findAllByOrderByCreatedAtDesc();
            case SHOPKEEPER -> complaints.findByShopOrderByCreatedAtDesc(u.shop);
            case CARDHOLDER -> complaints.findByCardholderOrderByCreatedAtDesc(u);
        };
    }

    @PostMapping("/complaints") Complaint file(@AuthenticationPrincipal Jwt t, @Valid @RequestBody NewComplaint in) {
        AppUser u = me(t, Role.CARDHOLDER);
        Complaint c = new Complaint();
        c.cardholder = u; c.shop = u.shop; c.subject = in.subject(); c.description = in.description();
        c.dueAt = Instant.now().plus(Duration.ofHours(slaHours));
        return complaints.save(c);
    }

    // Only officers change complaints: the shop being complained about must not close its own case
    @PatchMapping("/complaints/{id}") @Transactional Complaint update(@AuthenticationPrincipal Jwt t, @PathVariable Long id, @Valid @RequestBody Update in) {
        me(t, Role.OFFICER);
        if (in.status() != Status.IN_PROGRESS && in.status() != Status.RESOLVED) throw bad("Choose IN_PROGRESS or RESOLVED");
        Complaint c = complaints.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        // An escalated complaint stays escalated until resolved
        if (!(c.status == Status.ESCALATED && in.status() == Status.IN_PROGRESS)) c.status = in.status();
        c.note = in.note();
        return c;
    }

    @GetMapping("/dashboard") @Transactional List<ShopStats> dashboard(@AuthenticationPrincipal Jwt t) {
        me(t, Role.OFFICER);
        return shops.findAll().stream().map(s -> {
            var mine = complaints.findByShopOrderByCreatedAtDesc(s);
            Map<Long, BigDecimal> have = new HashMap<>();
            stocks.findByShopOrderByItemId(s).forEach(x -> have.put(x.item.id, x.quantity));
            // "Low" means less than five cards' monthly quota
            var low = items.findAll().stream()
                .filter(i -> have.getOrDefault(i.id, BigDecimal.ZERO).compareTo(i.monthlyQuota.multiply(BigDecimal.valueOf(5))) < 0)
                .map(i -> i.name).toList();
            return new ShopStats(s, mine.stream().filter(c -> c.status != Status.RESOLVED).count(),
                mine.stream().filter(c -> c.status == Status.ESCALATED).count(), low);
        }).toList();
    }
}
