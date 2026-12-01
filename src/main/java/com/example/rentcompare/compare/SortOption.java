package com.example.rentcompare.compare;

public enum SortOption {
    /** 최저가 낮은 순 */
    PRICE_ASC,
    /** 최저가 높은 순 */
    PRICE_DESC,
    /** 업체 간 가격 차이가 큰 순 (비교 효과가 큰 차량부터) */
    SAVINGS_DESC
}
