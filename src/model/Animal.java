/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * Base class for every reported animal.
 *
 * OOP concepts shown here:
 *  - ABSTRACTION: the class is "abstract", so you can never write "new Animal(...)".
 *    The system only ever rescues a specific kind of animal (Bird, Reptile, Mammal),
 *    so a plain "Animal" object would make no sense.
 *  - INHERITANCE: Bird, Reptile and Mammal "extend" this class and reuse its
 *    species/condition fields and getters instead of repeating them.
 *  - POLYMORPHISM: the three abstract methods below have no body here. Each subclass
 *    gives its own version (method overriding). Code elsewhere can call
 *    animal.getRiskFactor() without knowing which subclass it is, and Java picks the
 *    right version at run time (dynamic binding).
 *  - ENCAPSULATION: fields are private, so other classes can only read them through
 *    getters and can never change them.
 */
public abstract class Animal {

    // "private" = only this class can access the field directly (encapsulation).
    // "final"   = set once in the constructor and never changed afterwards.
    private final String species;
    private final AnimalCondition condition;

    // "protected" constructor: only subclasses (Bird, Reptile, Mammal) can call it,
    // through super(...). This is another way of stopping "new Animal(...)".
    protected Animal(String species, AnimalCondition condition) {
        // Input validation: refuse to create an object with bad data, so every
        // Animal that exists is guaranteed to be valid.
        if (species == null || species.isBlank()) {
            throw new IllegalArgumentException("Species must not be empty");
        }
        if (condition == null) {
            throw new IllegalArgumentException("Condition must not be null");
        }
        this.species = species.trim(); // trim() removes accidental spaces
        this.condition = condition;
    }

    /**
     * FACTORY METHOD: creates the right subclass from an AnimalType.
     * The console menu and CSV loader only know the type as data (e.g. "BIRD"),
     * so this one method decides which class to build. Callers get back an
     * Animal and never need to know which subclass it is (polymorphism).
     * static = called on the class itself: Animal.create(...), no object needed.
     *
     * The meaning of specialTrait depends on the type:
     * BIRD = can fly, REPTILE = venomous, MAMMAL = aggressive.
     */
    public static Animal create(AnimalType type, String species, AnimalCondition condition, boolean specialTrait) {
        if (type == null) {
            throw new IllegalArgumentException("Animal type must not be null");
        }
        switch (type) {
            case BIRD:
                return new Bird(species, condition, specialTrait);
            case REPTILE:
                return new Reptile(species, condition, specialTrait);
            case MAMMAL:
                return new Mammal(species, condition, specialTrait);
            default:
                throw new IllegalArgumentException("Unknown animal type: " + type);
        }
    }

    /** The yes/no question the console menu asks to set specialTrait for each type. */
    public static String specialTraitQuestion(AnimalType type) {
        switch (type) {
            case BIRD:
                return "Can the bird fly?";
            case REPTILE:
                return "Is the reptile venomous?";
            default:
                return "Is the mammal aggressive?";
        }
    }

    // ---- Abstract methods: every subclass MUST override these (polymorphism) ----

    /** The category used to match the animal with a rescue team. */
    public abstract AnimalType getType();

    /** Extra priority points caused by the kind of animal (e.g. venomous = more). */
    public abstract int getRiskFactor();

    /** The rescue skill a team needs to handle this animal. */
    public abstract String getRequiredSkill();

    // ---- Getters: read-only access to the private fields (encapsulation) ----

    public String getSpecies() {
        return species;
    }

    public AnimalCondition getCondition() {
        return condition;
    }

    // Overrides Object.toString() so printing an Animal gives readable text.
    // It calls getType(), which runs the subclass's version (polymorphism).
    @Override
    public String toString() {
        return getType() + " (" + species + ", " + condition + ")";
    }
}
