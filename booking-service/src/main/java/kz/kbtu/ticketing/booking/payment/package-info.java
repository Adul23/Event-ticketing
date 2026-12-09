/**
 * PaymentProvider and its two implementations (stub / real), chosen with @ConditionalOnProperty.
 * The card number is passed in and never stored; only last4 and an HMAC fingerprint are kept.
 */
package kz.kbtu.ticketing.booking.payment;
