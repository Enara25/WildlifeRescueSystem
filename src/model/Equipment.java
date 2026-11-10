/*
 * Urban Wildlife Rescue Coordination System
 * Author: Enara Wickramasinghe (RGU ID: 2522833)
 */
package model;

import java.util.Objects;

/**
 * A piece of rescue equipment, e.g. "animal carrier" or "climbing gear".
 *
 * Why override equals() and hashCode()?
 * By default Java treats two objects as equal only if they are the SAME object
 * in memory. Here, a team's "Net" and an incident's "net" are different objects,
 * but they mean the same equipment. Overriding equals() makes them equal by
 * name, so methods like list.contains(...) and list.containsAll(...) work
 * when checking whether a team owns the required equipment.
 */
public class Equipment {

    private final String name;

    public Equipment(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Equipment name must not be empty");
        }
        // Store in lower case so "Net", "NET" and " net " all become "net".
        this.name = name.trim().toLowerCase();
    }

    public String getName() {
        return name;
    }

    // Two Equipment objects are equal if their names are equal.
    @Override
    public boolean equals(Object o) {
        if (this == o) {                    // same object in memory
            return true;
        }
        if (!(o instanceof Equipment)) {    // null or a different type
            return false;
        }
        Equipment other = (Equipment) o;    // cast so we can read other.name
        return name.equals(other.name);
    }

    // Rule in Java: if you override equals(), you must also override hashCode(),
    // so equal objects give the same hash code (needed by HashSet/HashMap).
    @Override
    public int hashCode() {
        return Objects.hash(name);
    }

    @Override
    public String toString() {
        return name;
    }
}
