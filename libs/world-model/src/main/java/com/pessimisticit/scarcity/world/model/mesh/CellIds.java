package com.pessimisticit.scarcity.world.model.mesh;

/** Where a mesh takes the ids of the cells it makes from. */
public interface CellIds {

    /** An id no cell of the mesh has. */
    String next();
}
