package com.hanjan.settlement;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hanjan.settlement.SettlementDtos.SettlementRequest;
import com.hanjan.settlement.SettlementDtos.SettlementResult;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/settlements")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    /** 저장하지 않고 계산만 (누구나 사용 가능). 저장 API는 SettlementService 주석의 [DB] 참고 */
    @PostMapping("/calculate")
    public SettlementResult calculate(@Valid @RequestBody SettlementRequest request) {
        return settlementService.calculate(request);
    }
}
