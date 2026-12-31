package ph.para.shared.model

/** The train lines, each by the code a route and its stations name it by. */
public enum class RailLine(
    public val code: String,
) {
    Lrt1("LRT-1"),
    Lrt2("LRT-2"),
    Mrt3("MRT-3"),
}

/** What a trip rides, as its header names it: a line by its code, or the vehicle's own word. */
public enum class Vehicle(
    public val label: String,
) {
    Lrt1("LRT-1"),
    Lrt2("LRT-2"),
    Mrt3("MRT-3"),
    Jeepney("Jeepney"),
    EJeep("E-Jeep"),
    Bus("Bus"),
    Ferry("Ferry"),
    UvExpress("UV Express"),
    EdsaCarousel("EDSA Carousel"),
}

/** Every colour a card may wear: a road mode's first, in the order lists show them, then a line's. */
public enum class Livery {
    Jeep,
    UvExpress,
    EJeep,
    Bus,
    LightRailWayOne,
    LightRailWayTwo,
    MetroRailWayThree,
    Ferry,
    EdsaCarousel,
}
