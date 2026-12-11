/**
 * Kafka contracts shared by every service: one record per message type, topic names and the
 * type registry used by the deserializers.
 *
 * <p>Rules for all records:
 * <ul>
 *   <li>{@code messageId} (UUID) is the id of the message itself. Consumers store it in
 *       {@code processed_events} to be idempotent.</li>
 *   <li>{@code eventId} is always the catalog event (concert / match), never a message id.</li>
 *   <li>The Kafka record key is {@code bookingId}, so every message of one booking lands on the same
 *       partition and is consumed in order.</li>
 *   <li>The {@code __TypeId__} header carries the record's class name; consumers resolve it by its
 *       simple name through {@link kz.kbtu.ticketing.common.events.EventTypes}.</li>
 *   <li>Changes must stay backward compatible: add fields, never rename or remove them. A breaking
 *       change bumps {@code schemaVersion}.</li>
 * </ul>
 */
package kz.kbtu.ticketing.common.events;
