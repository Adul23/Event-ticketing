package kz.kbtu.ticketing.catalog.application;

/** Who is calling: the JWT subject and the roles that matter to the catalog. Anonymous for public reads. */
public record Actor(String id, boolean organizer, boolean admin) {

    public static final Actor ANONYMOUS = new Actor(null, false, false);

    public boolean canCreateEvents() {
        return organizer || admin;
    }
}
