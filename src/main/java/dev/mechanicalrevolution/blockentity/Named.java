package dev.mechanicalrevolution.blockentity;

/** A block entity to which players can give a name. */
public interface Named {
	String givenName();

	/** Called on the server. The name may still contain nonsense. */
	void setGivenName(String name);
}
