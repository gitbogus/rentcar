package com.example.rentcompare.domain;

public enum Region {
    SEOUL("서울"), BUSAN("부산"), JEJU("제주"), DAEGU("대구"), GWANGJU("광주"), GANGNEUNG("강릉");

    private final String label;

    Region(String label) { this.label = label; }

    public String label() { return label; }
}
