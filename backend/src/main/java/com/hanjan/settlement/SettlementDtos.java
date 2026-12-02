package com.hanjan.settlement;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public final class SettlementDtos {

    private SettlementDtos() {}

    /** unit: 송금액 올림 단위 (1, 10, 100, 1000) */
    public record SettlementRequest(
            @NotNull(message = "함께한 사람을 입력하세요.") List<String> members,
            @Min(value = 1, message = "올림 단위는 1원 이상이어야 해요.") int unit,
            @NotNull(message = "차수를 입력하세요.") @Valid List<RoundRequest> rounds) {}

    /** 차수 한 개: 금액, 계산한 사람(그 차수의 총무), 참석자 */
    public record RoundRequest(
            String name,
            @PositiveOrZero(message = "금액은 0원 이상이어야 해요.") long amount,
            String payer,
            List<String> attendees) {}

    /** paid: 먼저 낸 돈, share: 내 몫, balance: + 받을 돈 / − 보낼 돈 */
    public record PersonResult(String name, long paid, long share, long balance) {}

    /** exact: 정확한 금액, amount: 올림 단위를 적용한 실제 송금액 */
    public record Transfer(String from, String to, long exact, long amount) {}

    public record SettlementResult(long total, List<PersonResult> people, List<Transfer> transfers,
                                   List<String> skippedRounds, long roundingExtra) {}
}
