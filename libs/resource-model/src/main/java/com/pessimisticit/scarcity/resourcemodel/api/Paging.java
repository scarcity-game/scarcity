package com.pessimisticit.scarcity.resourcemodel.api;

import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import java.util.Map;

/**
 * The page a request asks for (docs/resources.md, "Pages"): {@code page} from 0, {@code size}
 * 1..{@link ResourceStore#MAX_SIZE}.
 */
public record Paging(int page, int size) {

    private static final int DEFAULT_SIZE = 50;

    /**
     * Read from a request's parameters; a size above the most counts as the most.
     *
     * @throws IllegalArgumentException if one is no integer, {@code page} is negative or {@code size} below 1 (a 400)
     */
    public static Paging of(Map<String, String> params) {
        int page = intParam(params, "page", 0);
        if (page < 0) {
            throw new IllegalArgumentException("page must be >= 0");
        }
        int size = intParam(params, "size", DEFAULT_SIZE);
        if (size < 1) {
            throw new IllegalArgumentException("size must be >= 1");
        }
        return new Paging(page, Math.min(size, ResourceStore.MAX_SIZE));
    }

    private static int intParam(Map<String, String> params, String name, int dflt) {
        String text = params.get(name);
        if (text == null || text.isEmpty()) {
            return dflt;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(name + " must be an integer");
        }
    }
}
