
package com.tradepilot.repository;

import com.tradepilot.entity.PaperTrade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaperTradeRepository
        extends JpaRepository<PaperTrade, Long> {

    List<PaperTrade> findByStatusOrderByIdAsc(String status);
}
