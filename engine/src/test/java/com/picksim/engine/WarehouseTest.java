package com.picksim.engine;

import com.picksim.engine.model.Location;
import com.picksim.engine.model.Warehouse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WarehouseTest {

    private final Warehouse warehouse = new Warehouse(3, 10, 5, 1);

    @Test
    void walksStraightWithinAnAisle() {
        assertThat(warehouse.distance(new Location(1, 2), new Location(1, 9))).isEqualTo(7);
    }

    @Test
    void usesTheFrontWhenThatIsShorter() {
        // 2 to the front + 5 across + 3 in
        assertThat(warehouse.distance(new Location(0, 2), new Location(1, 3))).isEqualTo(10);
    }

    @Test
    void usesTheBackWhenThatIsShorter() {
        // The back is at bay 11: 2 out + 5 across + 1 in
        assertThat(warehouse.distance(new Location(0, 9), new Location(1, 10))).isEqualTo(8);
    }

    @Test
    void tripStartsAndEndsAtTheDepot() {
        // out: 5 across + 4 in, and the same way back
        assertThat(warehouse.tripDistance(List.of(new Location(1, 4)))).isEqualTo(18);
    }

    @Test
    void rejectsImpossibleLayoutsAndUnknownShelves() {
        assertThatThrownBy(() -> new Warehouse(0, 10, 5, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Warehouse(1, 10, Double.NaN, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> warehouse.itemAt(3, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> warehouse.itemAt(0, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
