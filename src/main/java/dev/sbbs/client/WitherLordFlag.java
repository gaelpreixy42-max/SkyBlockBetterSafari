package dev.sbbs.client;

/** Carried by a wither's render state: which of the lords it is to be drawn as, if any. */
public interface WitherLordFlag {

	WitherLords.Lord sbbs$lord();

	void sbbs$lord(WitherLords.Lord lord);
}
