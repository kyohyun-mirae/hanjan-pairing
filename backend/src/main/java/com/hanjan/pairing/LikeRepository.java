package com.hanjan.pairing;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** pairing_like 테이블 + 인기 조합 집계 */
public interface LikeRepository extends JpaRepository<PairingLike, Long> {

    long countByPairKey(String pairKey);

    boolean existsByPairKeyAndClientId(String pairKey, String clientId);

    Optional<PairingLike> findByPairKeyAndClientId(String pairKey, String clientId);

    /** 랭킹 한 줄: 조합 키 + 좋아요 수 */
    interface PairCount {
        String getPairKey();
        Long getLikes();
    }

    /**
     * 인기 조합 랭킹 (GROUP BY 집계)
     * SQL로는: SELECT pair_key, COUNT(*) FROM pairing_like GROUP BY pair_key ORDER BY COUNT(*) DESC LIMIT ?
     */
    @Query("select l.pairKey as pairKey, count(l) as likes from PairingLike l "
            + "group by l.pairKey order by count(l) desc, l.pairKey asc")
    List<PairCount> findRanking(Pageable pageable);
}
