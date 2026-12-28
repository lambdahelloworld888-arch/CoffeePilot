package com.maisui.cafe.model;

/** 商品分类。 */
public record Category(int id, String name) {

    @Override
    public String toString() {
        return name;
    }
}
