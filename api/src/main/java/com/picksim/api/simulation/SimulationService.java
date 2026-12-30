package com.picksim.api.simulation;

import com.picksim.api.error.InvalidRequestException;
import com.picksim.api.error.NotFoundException;
import com.picksim.api.simulation.RunSimulationRequest.LineRequest;
import com.picksim.api.simulation.RunSimulationRequest.OrderRequest;
import com.picksim.api.warehouse.WarehouseEntity;
import com.picksim.api.warehouse.WarehouseRepository;
import com.picksim.engine.model.Location;
import com.picksim.engine.model.Order;
import com.picksim.engine.model.OrderLine;
import com.picksim.engine.model.Warehouse;
import com.picksim.engine.simulation.OrderGenerator;
import com.picksim.engine.simulation.SimulationConfig;
import com.picksim.engine.simulation.SimulationResult;
import com.picksim.engine.simulation.WarehouseSimulator;
import com.picksim.engine.strategy.StrategyType;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Connects the web and database layers to the engine.
 * There is deliberately no transaction around the simulation itself, so a database connection
 * is not held while the CPU works. Each repository call has its own short transaction.
 */
@Service
class SimulationService {

    private final WarehouseRepository warehouses;
    private final SimulationRunRepository runs;

    SimulationService(WarehouseRepository warehouses, SimulationRunRepository runs) {
        this.warehouses = warehouses;
        this.runs = runs;
    }

    SimulationResponse run(RunSimulationRequest request, String username) {
        WarehouseEntity entity = findWarehouse(request.warehouseId());
        List<Order> orders = toOrders(request.orders(), entity.toDomain());
        SimulationRunEntity run = simulate(entity, request.strategy(), request.pickers(), null, orders, username);
        return runs.save(run).toResponse();
    }

    List<SimulationResponse> compare(CompareStrategiesRequest request, String username) {
        WarehouseEntity entity = findWarehouse(request.warehouseId());
        Warehouse warehouse = entity.toDomain();
        if (request.linesPerOrder() > warehouse.aisles() * warehouse.baysPerAisle()) {
            throw new InvalidRequestException("linesPerOrder is larger than the number of shelves");
        }
        List<Order> orders = new OrderGenerator(warehouse)
                .generate(request.seed(), request.orderCount(), request.linesPerOrder());
        List<SimulationRunEntity> results = Arrays.stream(StrategyType.values())
                .map(strategy -> simulate(entity, strategy, request.pickers(), request.seed(), orders, username))
                .toList();
        return runs.saveAll(results).stream().map(SimulationRunEntity::toResponse).toList();
    }

    /**
     * Someone else's run answers 404, exactly like a run that does not exist. A 403 would tell the
     * caller that the id exists, so they could find out which runs other people have.
     */
    SimulationResponse get(long id, Viewer viewer) {
        var run = viewer.admin() ? runs.findById(id) : runs.findByIdAndCreatedBy(id, viewer.username());
        return run.map(SimulationRunEntity::toResponse)
                .orElseThrow(() -> new NotFoundException("Simulation " + id + " does not exist"));
    }

    List<SimulationResponse> latestFor(long warehouseId, Viewer viewer) {
        findWarehouse(warehouseId);
        var latest = viewer.admin()
                ? runs.findTop50ByWarehouseIdOrderByIdDesc(warehouseId)
                : runs.findTop50ByWarehouseIdAndCreatedByOrderByIdDesc(warehouseId, viewer.username());
        return latest.stream()
                .map(SimulationRunEntity::toResponse)
                .toList();
    }

    private SimulationRunEntity simulate(WarehouseEntity entity, StrategyType strategy, int pickers, Long seed,
                                         List<Order> orders, String username) {
        SimulationResult result = new WarehouseSimulator(entity.toDomain(), SimulationConfig.withPickers(pickers))
                .run(orders, strategy.create());
        return new SimulationRunEntity(entity, strategy, pickers, seed, result, username, Instant.now());
    }

    private WarehouseEntity findWarehouse(long id) {
        return warehouses.findById(id)
                .orElseThrow(() -> new NotFoundException("Warehouse " + id + " does not exist"));
    }

    private static List<Order> toOrders(List<OrderRequest> requests, Warehouse warehouse) {
        List<Order> orders = new ArrayList<>(requests.size());
        for (OrderRequest request : requests) {
            List<OrderLine> lines = request.lines().stream().map(line -> toOrderLine(line, warehouse)).toList();
            orders.add(new Order("order-" + (orders.size() + 1), lines));
        }
        return orders;
    }

    private static OrderLine toOrderLine(LineRequest line, Warehouse warehouse) {
        if (!warehouse.contains(new Location(line.aisle(), line.bay()))) {
            throw new InvalidRequestException(
                    "This warehouse has no shelf at aisle " + line.aisle() + ", bay " + line.bay()
                            + ". Aisles are numbered 0 to " + (warehouse.aisles() - 1)
                            + " and bays 1 to " + warehouse.baysPerAisle() + ".");
        }
        return new OrderLine(warehouse.itemAt(line.aisle(), line.bay()), line.quantity());
    }
}
