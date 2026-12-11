package kz.kbtu.ticketing.catalog.application;

import kz.kbtu.ticketing.common.web.NotFoundException;

public class EventNotFoundException extends NotFoundException {

    public EventNotFoundException(Long id) {
        super("Event " + id + " not found");
    }
}
