package com.pessimisticit.scarcity.subscriptions;

import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

/** {@link SubscriptionsProperties} bound as Spring binds them at startup, so the defaults are the record's. */
final class TestProperties {

    private TestProperties() {
    }

    /**
     * The properties with these {@code key, value} pairs (keys under {@code scarcity.subscriptions}) and defaults
     * elsewhere.
     */
    static SubscriptionsProperties with(String... keyValues) {
        Map<String, String> configMap = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            configMap.put("scarcity.subscriptions." + keyValues[i], keyValues[i + 1]);
        }
        return new Binder(new MapConfigurationPropertySource(configMap))
                .bindOrCreate("scarcity.subscriptions", SubscriptionsProperties.class);
    }
}
