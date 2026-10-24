package com.example.demo.common.repository;

/** Typed aggregate projection; identifiers refer to the grouping entity. */
public interface EntityCount {
    Long getId();
    Long getCount();
}
