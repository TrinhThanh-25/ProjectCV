package com.example.demo.promotion.dto.response;

import java.math.BigDecimal;

public record CartEvaluationResponse(boolean applicable, BigDecimal savings, String currency) {}
