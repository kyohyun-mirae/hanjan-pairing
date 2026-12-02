package com.hanjan.pairing;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hanjan.pairing.PairingDtos.HistoryResponse;
import com.hanjan.pairing.PairingDtos.LikeRequest;
import com.hanjan.pairing.PairingDtos.LikeResponse;
import com.hanjan.pairing.PairingDtos.RankItem;
import com.hanjan.pairing.PairingDtos.RecommendRequest;
import com.hanjan.pairing.PairingDtos.RecommendResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/pairings")
public class PairingController {

    private final PairingService pairingService;

    public PairingController(PairingService pairingService) {
        this.pairingService = pairingService;
    }

    @PostMapping("/recommend")
    public RecommendResponse recommend(@Valid @RequestBody RecommendRequest request,
                                       @RequestHeader(value = "X-Client-Id", defaultValue = "anonymous") String clientId) {
        return pairingService.recommend(request.kind(), request.subject(), clientId, request.refresh());
    }

    @PostMapping("/likes")
    public LikeResponse like(@Valid @RequestBody LikeRequest request,
                             @RequestHeader(value = "X-Client-Id", defaultValue = "anonymous") String clientId) {
        return pairingService.toggleLike(request.pairKey(), clientId);
    }

    /** AI 질문 기록: GET /api/pairings/history?kind=DRINK&subject=소주 */
    @GetMapping("/history")
    public HistoryResponse history(@RequestParam PairingKind kind, @RequestParam String subject) {
        return pairingService.history(kind, subject);
    }

    @GetMapping("/ranking")
    public List<RankItem> ranking() {
        return pairingService.ranking();
    }
}
