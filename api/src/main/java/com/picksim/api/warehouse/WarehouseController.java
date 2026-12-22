package com.picksim.api.warehouse;

import com.picksim.api.error.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/warehouses")
class WarehouseController {

    private final WarehouseRepository warehouses;

    WarehouseController(WarehouseRepository warehouses) {
        this.warehouses = warehouses;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    WarehouseResponse create(@Valid @RequestBody CreateWarehouseRequest request) {
        WarehouseEntity entity = new WarehouseEntity(request.name().strip(), request.aisles(), request.baysPerAisle(),
                request.aisleSpacingMetres(), request.baySpacingMetres());
        return WarehouseResponse.from(warehouses.save(entity));
    }

    @GetMapping
    List<WarehouseResponse> list() {
        return warehouses.findAll(Sort.by("id")).stream().map(WarehouseResponse::from).toList();
    }

    @GetMapping("/{id}")
    WarehouseResponse get(@PathVariable long id) {
        return warehouses.findById(id)
                .map(WarehouseResponse::from)
                .orElseThrow(() -> new NotFoundException("Warehouse " + id + " does not exist"));
    }
}
