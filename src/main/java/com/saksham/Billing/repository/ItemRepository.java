package com.saksham.Billing.repository;

import com.saksham.Billing.entity.ItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ItemRepository extends JpaRepository<ItemEntity, Long> {

    Optional<ItemEntity> findByItemId(String id);

    List<ItemEntity> findByItemIdIn(Collection<String> itemIds);

    Integer countByCategoryId(Long id);
}
