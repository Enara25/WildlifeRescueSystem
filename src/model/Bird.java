/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * A reported bird.
 *
 * INHERITANCE: "extends Animal" means a Bird IS-A Animal. It gets species,
 * condition and their getters from Animal, and only adds what is special
 * about birds (whether it can fly).
 * POLYMORPHISM: it overrides the three abstract methods with bird-specific answers.
 */
public class Bird extends Animal {

    // Extra field only birds have.
    private final boolean canFly;

    public Bird(String species, AnimalCondition condition, boolean canFly) {
        // super(...) calls the Animal constructor, which validates and stores
        // species and condition. It must be the first line of a subclass constructor.
        super(species, condition);
        this.canFly = canFly;
    }

    // @Override tells the compiler we are replacing a parent method. If the
    // method name or parameters were wrong, the code would not compile.
    @Override
    public AnimalType getType() {
        return AnimalType.BIRD;
    }

    // A bird that cannot fly is more at risk from traffic and predators,
    // so it adds more priority points. (condition ? valueIfTrue : valueIfFalse)
    @Override
    public int getRiskFactor() {
        return canFly ? 5 : 10;
    }

    @Override
    public String getRequiredSkill() {
        return "bird handling";
    }

    public boolean canFly() {
        return canFly;
    }
}
