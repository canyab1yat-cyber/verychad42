package com.example.orbital.server;

import java.util.UUID;

/** Поэтапное разрушение, выполняемое по кусочку за тик. */
interface Job {
    /** @return true, когда всё сделано. */
    boolean tick();
    UUID owner();
}
