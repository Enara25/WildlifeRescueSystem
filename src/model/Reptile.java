/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * A reported reptile.
 *
 * INHERITANCE: a Reptile IS-A Animal and reuses Animal's fields and getters.
 * POLYMORPHISM: same three methods as Bird and Mammal, but different answers.
 * A venomous reptile is dangerous to the public, so it scores higher and
 * needs a specialist team.
 */
public class Reptile extends Animal {

    // Extra field only reptiles have.
    private final boolean venomous;

    public Reptile(String species, AnimalCondition condition, boolean venomous) {
        super(species, condition); // let Animal validate and store the shared data
        this.venomous = venomous;
    }

    @Override
    public AnimalType getType() {
        return AnimalType.REPTILE;
    }

    // Highest risk factor of all animals: a venomous snake in a garden
    // is a danger to people as well as to itself.
    @Override
    public int getRiskFactor() {
        return venomous ? 20 : 5;
    }

    // The required skill depends on the object's own data, which is
    // exactly why this is a method on the object (polymorphism + encapsulation).
    @Override
    public String getRequiredSkill() {
        return venomous ? "venomous reptile handling" : "reptile handling";
    }

    public boolean isVenomous() {
        return venomous;
    }
}
