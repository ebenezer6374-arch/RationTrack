package com.rationtrack;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.stereotype.Repository;

interface ShopRepo extends JpaRepository<Shop, Long> { boolean existsByCode(String code); }
interface UserRepo extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);
    boolean existsByUsername(String username);
    List<AppUser> findByRoleAndShopOrderByFullName(Role role, Shop shop);
}
interface ItemRepo extends JpaRepository<Item, Long> {}
interface StockRepo extends JpaRepository<Stock, Long> {
    List<Stock> findByShopOrderByItemId(Shop shop);
    /** SELECT ... FOR UPDATE: other issues of this item at this shop wait until we commit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Stock> findByShopAndItem(Shop shop, Item item);
}
interface TxnRepo extends JpaRepository<RationTxn, Long> {
    @Query("select coalesce(sum(t.quantity),0) from RationTxn t where t.cardholder = ?1 and t.item = ?2 and t.createdAt >= ?3")
    BigDecimal usedSince(AppUser holder, Item item, Instant since);
    List<RationTxn> findTop50ByCardholderOrderByCreatedAtDesc(AppUser holder);
    List<RationTxn> findTop50ByShopOrderByCreatedAtDesc(Shop shop);
}
interface ComplaintRepo extends JpaRepository<Complaint, Long> {
    List<Complaint> findByCardholderOrderByCreatedAtDesc(AppUser holder);
    List<Complaint> findByShopOrderByCreatedAtDesc(Shop shop);
    List<Complaint> findAllByOrderByCreatedAtDesc();
    List<Complaint> findByStatusInAndDueAtBefore(List<Status> statuses, Instant now);
}
