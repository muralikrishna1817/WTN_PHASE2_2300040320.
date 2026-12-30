package com.library.book.repository;

import com.library.book.entity.StockHold;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StockHoldRepository extends JpaRepository<StockHold, Long> {
    Optional<StockHold> findByStockRef(String stockRef);
}
