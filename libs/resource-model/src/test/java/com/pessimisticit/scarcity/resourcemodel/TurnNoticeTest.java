package com.pessimisticit.scarcity.resourcemodel;

import static com.pessimisticit.scarcity.resourcemodel.Changes.batch;
import static com.pessimisticit.scarcity.resourcemodel.Changes.change;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

/** Which batches give a turn notice; {@link AreaChannelsTest} sends the ones an advance usually makes. */
class TurnNoticeTest {

    private static final String AREA = "area:1";
    private static final String TRACEPARENT = "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01";

    @Test
    void aStubOfTheAreaSaysToReadIt() {
        ChangeBatch.Change stub = change(AREA, ResourceKind.AREA, 5, null, null).stub();
        assertThat(batch(AREA, List.of(stub), TRACEPARENT).turnNotice())
                .contains(new TurnNotice(AREA, null, true, TRACEPARENT));
    }

    @Test
    void aStubOfAnEntityGivesNoNotice() {
        ChangeBatch.Change stub = change("entity:1", 5, null).stub();
        assertThat(batch(AREA, List.of(stub), TRACEPARENT).turnNotice()).isEmpty();
    }

    @Test
    void anAreaUpdateThatLeavesTheActiveEntityAloneGivesNoNotice() {
        ObjectNode set = Json.MAPPER.createObjectNode().put("time", 12.5);
        ChangeBatch.Change update = change(AREA, ResourceKind.AREA, 5, set, null);
        assertThat(batch(AREA, List.of(update), TRACEPARENT).turnNotice()).isEmpty();
    }
}
