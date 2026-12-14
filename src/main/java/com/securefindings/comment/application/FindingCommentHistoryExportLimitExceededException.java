package com.securefindings.comment.application;

public class FindingCommentHistoryExportLimitExceededException
        extends RuntimeException {

    private final int maximumRows;

    public FindingCommentHistoryExportLimitExceededException(int maximumRows) {
        super("La exportación supera el máximo de "
                + maximumRows
                + " revisiones de comentarios");
        this.maximumRows = maximumRows;
    }

    public int maximumRows() {
        return maximumRows;
    }
}