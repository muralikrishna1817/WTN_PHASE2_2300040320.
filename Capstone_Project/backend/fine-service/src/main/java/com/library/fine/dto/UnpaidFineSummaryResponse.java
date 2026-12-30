package com.library.fine.dto;

import java.math.BigDecimal;

public record UnpaidFineSummaryResponse(Long memberId, BigDecimal unpaidTotal) {
}
