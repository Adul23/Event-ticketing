/**
 * Kafka: publishes bookings.events after commit, listens to seats.events (group booking-service),
 * idempotent through processed_events.
 */
package kz.kbtu.ticketing.booking.messaging;
