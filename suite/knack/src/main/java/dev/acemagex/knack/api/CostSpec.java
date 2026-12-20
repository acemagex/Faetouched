package dev.acemagex.knack.api;

import dev.acemagex.heddle.api.Quantity;

/** One of a knack's costs. amount: server only; on a client a constant 0. Since 0.1.0. */
public record CostSpec(CostWhen when, Quantity amount) { }
