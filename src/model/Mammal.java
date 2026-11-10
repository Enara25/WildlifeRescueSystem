/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

/**
 * A reported mammal (e.g. monkey, dog, loris).
 *
 * INHERITANCE: a Mammal IS-A Animal.
 * POLYMORPHISM: overrides the abstract methods with mammal-specific answers.
 * An aggressive mammal (e.g. a frightened monkey) is riskier to approach.
 */
public class Mammal extends Animal {

    // Extra field only mammals have.
    private final boolean aggressive;

    public Mammal(String species, AnimalCondition condition, boolean aggressive) {
        super(species, condition); // Animal's constructor handles the shared fields
        this.aggressive = aggressive;
    }

    @Override
    public AnimalType getType() {
        return AnimalType.MAMMAL;
    }

    @Override
    public int getRiskFactor() {
        return aggressive ? 15 : 5;
    }

    @Override
    public String getRequiredSkill() {
        return "mammal handling";
    }

    public boolean isAggressive() {
        return aggressive;
    }
}
