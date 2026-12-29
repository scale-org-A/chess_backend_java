package com.chess.repository;

import com.chess.entity.GameHistory;
import com.chess.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GameHistoryRepository extends JpaRepository<GameHistory, UUID> {

    Page<GameHistory> findByWhitePlayerOrBlackPlayerOrderByStartedAtDesc(
            User whitePlayer, User blackPlayer, Pageable pageable);

    List<GameHistory> findByGameIdOrderByEndedAtDesc(String gameId);
}


