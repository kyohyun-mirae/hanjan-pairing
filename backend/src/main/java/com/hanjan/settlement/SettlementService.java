package com.hanjan.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;

import com.hanjan.settlement.SettlementDtos.PersonResult;
import com.hanjan.settlement.SettlementDtos.RoundRequest;
import com.hanjan.settlement.SettlementDtos.SettlementRequest;
import com.hanjan.settlement.SettlementDtos.SettlementResult;
import com.hanjan.settlement.SettlementDtos.Transfer;

/**
 * 더치페이 계산 — 차수마다 참석자와 계산한 사람(총무)이 다를 수 있음
 *  1) 차수별 1인당 몫 = 차수 금액 ÷ 그 차수 참석 인원
 *  2) 사람별 잔액 = 내가 먼저 계산한 돈 − 내 몫 합계  (+면 받을 돈, −면 보낼 돈)
 *  3) 보낼 사람과 받을 사람을 큰 금액부터 짝지어 송금 횟수를 줄임
 *  4) 송금액은 올림 단위로 올림 → 올림 차액은 받는 사람 몫
 *
 * 계산 자체는 DB가 필요 없음.
 * [DB] 정산을 저장하려면 (기획 확장)
 *      settlement(id, owner_id, unit, created_at)
 *      settlement_round(id, settlement_id, name, amount, payer_name)
 *      settlement_attendee(round_id, member_name)
 *      settlement_transfer(id, settlement_id, from_name, to_name, amount, done)  ← "보냄" 체크 저장
 *      API: POST /api/settlements (저장), PATCH /api/settlements/{id}/transfers/{tid} (보냄 표시)
 */
@Service
public class SettlementService {

    public SettlementResult calculate(SettlementRequest request) {
        List<String> members = request.members().stream().map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
        long unit = Math.max(1, request.unit());

        List<RoundRequest> valid = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (RoundRequest r : request.rounds()) {
            List<String> attendees = r.attendees() == null ? List.of() : r.attendees().stream().filter(members::contains).toList();
            if (r.amount() <= 0) continue;
            if (attendees.isEmpty() || r.payer() == null || !members.contains(r.payer())) {
                skipped.add(r.name() == null || r.name().isBlank() ? "이름 없는 차수" : r.name());
                continue;
            }
            valid.add(new RoundRequest(r.name(), r.amount(), r.payer(), attendees));
        }

        long total = valid.stream().mapToLong(RoundRequest::amount).sum();
        List<PersonResult> people = new ArrayList<>();
        for (String m : members) {
            long paid = valid.stream().filter(r -> r.payer().equals(m)).mapToLong(RoundRequest::amount).sum();
            double share = valid.stream()
                    .filter(r -> r.attendees().contains(m))
                    .mapToDouble(r -> (double) r.amount() / r.attendees().size())
                    .sum();
            people.add(new PersonResult(m, paid, Math.round(share), Math.round(paid - share)));
        }

        List<Transfer> transfers = settle(people, unit);
        long extra = transfers.stream().mapToLong(t -> t.amount() - t.exact()).sum();
        return new SettlementResult(total, people, transfers, skipped, extra);
    }

    /** 보낼 사람(잔액 −)과 받을 사람(잔액 +)을 큰 금액부터 짝지음 */
    private List<Transfer> settle(List<PersonResult> people, long unit) {
        List<long[]> give = new ArrayList<>();   // [사람 인덱스, 남은 금액]
        List<long[]> take = new ArrayList<>();
        for (int i = 0; i < people.size(); i++) {
            long b = people.get(i).balance();
            if (b < 0) give.add(new long[]{i, -b});
            if (b > 0) take.add(new long[]{i, b});
        }
        Comparator<long[]> byAmountDesc = Comparator.comparingLong((long[] a) -> a[1]).reversed();
        give.sort(byAmountDesc);
        take.sort(byAmountDesc);

        List<Transfer> transfers = new ArrayList<>();
        int gi = 0, ti = 0;
        while (gi < give.size() && ti < take.size()) {
            long amount = Math.min(give.get(gi)[1], take.get(ti)[1]);
            if (amount > 0) {
                long rounded = (amount + unit - 1) / unit * unit;   // 올림
                transfers.add(new Transfer(people.get((int) give.get(gi)[0]).name(),
                        people.get((int) take.get(ti)[0]).name(), amount, rounded));
            }
            give.get(gi)[1] -= amount;
            take.get(ti)[1] -= amount;
            if (give.get(gi)[1] <= 0) gi++;
            if (take.get(ti)[1] <= 0) ti++;
        }
        return transfers;
    }
}
