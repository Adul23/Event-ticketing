/**
 * The only synchronous call: booking -> catalog GET /api/v1/events/{id} through an HTTP interface,
 * with @Retry and @CircuitBreaker(name = "catalog").
 */
package kz.kbtu.ticketing.booking.catalog;
