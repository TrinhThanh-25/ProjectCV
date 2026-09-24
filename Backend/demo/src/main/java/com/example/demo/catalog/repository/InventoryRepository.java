package com.example.demo.catalog.repository;

import com.example.demo.catalog.entity.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {
}
