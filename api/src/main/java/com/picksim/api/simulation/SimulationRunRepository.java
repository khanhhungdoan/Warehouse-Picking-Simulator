package com.picksim.api.simulation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface SimulationRunRepository extends JpaRepository<SimulationRunEntity, Long> {

    List<SimulationRunEntity> findTop50ByWarehouseIdOrderByIdDesc(long warehouseId);

    List<SimulationRunEntity> findTop50ByWarehouseIdAndCreatedByOrderByIdDesc(long warehouseId, String createdBy);

    Optional<SimulationRunEntity> findByIdAndCreatedBy(long id, String createdBy);
}
