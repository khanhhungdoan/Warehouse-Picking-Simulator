package com.picksim.api.simulation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface SimulationRunRepository extends JpaRepository<SimulationRunEntity, Long> {

    List<SimulationRunEntity> findTop50ByWarehouseIdOrderByIdDesc(long warehouseId);
}
