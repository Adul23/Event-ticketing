package kz.kbtu.ticketing.booking.catalog;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/** HTTP interface (week 10): Spring generates the implementation on top of a RestClient. */
@HttpExchange("/api/v1/events")
public interface CatalogClient {

    @GetExchange("/{id}")
    CatalogEventResponse getEvent(@PathVariable Long id);
}
