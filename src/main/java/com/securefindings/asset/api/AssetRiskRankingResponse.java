package com.securefindings.asset.api;

import java.util.List;
import java.util.Objects;

public record AssetRiskRankingResponse(
        List<AssetRiskRankingItemResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    public AssetRiskRankingResponse {
        content = List.copyOf(
                Objects.requireNonNull(content, "El contenido no puede ser nulo"));
    }
}