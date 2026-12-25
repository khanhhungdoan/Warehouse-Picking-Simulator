package com.picksim.api.simulation;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api")
class SimulationController {

    private final SimulationService service;

    SimulationController(SimulationService service) {
        this.service = service;
    }

    @PostMapping("/simulations")
    @ResponseStatus(HttpStatus.CREATED)
    SimulationResponse run(@Valid @RequestBody RunSimulationRequest request, Principal user) {
        return service.run(request, user.getName());
    }

    @PostMapping("/comparisons")
    @ResponseStatus(HttpStatus.CREATED)
    List<SimulationResponse> compare(@Valid @RequestBody CompareStrategiesRequest request, Principal user) {
        return service.compare(request, user.getName());
    }

    @GetMapping("/simulations/{id}")
    SimulationResponse get(@PathVariable long id, Authentication user) {
        return service.get(id, Viewer.of(user));
    }

    /** The 50 newest runs for one warehouse that this user may see. */
    @GetMapping("/simulations")
    List<SimulationResponse> latest(@RequestParam long warehouseId, Authentication user) {
        return service.latestFor(warehouseId, Viewer.of(user));
    }
}
