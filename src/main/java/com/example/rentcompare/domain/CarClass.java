package com.example.rentcompare.domain;

public enum CarClass {
    COMPACT("경형", 40_000),
    SMALL("소형", 55_000),
    MID("중형", 70_000),
    LARGE("대형", 100_000),
    SUV("SUV", 90_000),
    VAN("승합", 120_000),
    EV("전기차", 80_000);

    private final String label;
    private final long baseDailyRate;

    CarClass(String label, long baseDailyRate) {
        this.label = label;
        this.baseDailyRate = baseDailyRate;
    }

    public String label() { return label; }

    /** 시드 데이터 생성 시 기준이 되는 1일 요금(원) */
    public long baseDailyRate() { return baseDailyRate; }
}
