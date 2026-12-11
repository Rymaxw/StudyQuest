package com.studyquest.item;

public final class InsufficientGoldException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int required;
    private final int current;

    public InsufficientGoldException(String message) {
        super(message);
        this.required = 0;
        this.current = 0;
    }

    public InsufficientGoldException(int required, int current) {
        super("Gold tidak mencukupi! Dibutuhkan: " + required + ", Gold saat ini: " + current + ".");
        this.required = required;
        this.current = current;
    }

    public int getRequired() {
        return this.required;
    }

    public int getCurrent() {
        return this.current;
    }
}
