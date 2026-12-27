package dev.mechanicalrevolution.blockentity;

/** A block entity to which players can give a name. */
public interface Named {
	String givenName();

	/** Called on the server. The name may still contain nonsense. */
	void setGivenName(String name);

	/** Whether players may delete the name. */
	default boolean mayBeNameless() {
		return false;
	}

	/** What the name is good for: the part behind {@code adjust.mechanical_revolution.} in the language files. */
	default String nameLabel() {
		return "name";
	}
}
