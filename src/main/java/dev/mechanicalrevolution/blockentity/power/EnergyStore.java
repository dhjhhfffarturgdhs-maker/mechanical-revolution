package dev.mechanicalrevolution.blockentity.power;

/** Something that stores electricity, measured in joules. */
public interface EnergyStore {
	double energy();

	double capacity();

	/** Takes out up to the given amount and returns what was there. */
	double drain(double joules);

	/** Puts in up to the given amount and returns what fitted. */
	double charge(double joules);
}
