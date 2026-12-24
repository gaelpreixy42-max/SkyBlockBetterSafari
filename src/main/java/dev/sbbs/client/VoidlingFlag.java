package dev.sbbs.client;

/** Carried by a mob's render state: which of SBBS's looks it is to have, if any. */
public interface VoidlingFlag {

	int NONE = 0;
	int EXTREMIST = 1;
	int FANATIC = 2;
	/** Voidgloom Seraph I; II, III and IV are the three numbers after it. */
	int SERAPH = 3;
	/** Revenant Horror I; the four numbers after it are II to IV and the Atoned Horror, its fifth. */
	int REVENANT = 7;
	/** Tarantula Broodfather I; then II to IV and the Primordial, its fifth. */
	int TARANTULA = 12;
	/** Inferno Demonlord I; then II to IV. */
	int DEMONLORD = 17;
	/** Sven Packmaster I; then II to IV and the Packmaster Soul, its fifth. */
	int SVEN = 21;
	/** Riftstalker Bloodfiend I; then II to V. */
	int BLOODFIEND = 26;
	/** The Crypt Ghoul; the Golden Ghoul is the number after it. */
	int GHOUL = 31;
	/** The Zealot of the End; then its Bruiser and the Special one. */
	int ZEALOT = 33;
	int ZEALOT_BRUISER = 34;
	int ZEALOT_SPECIAL = 35;
	int FLAMING_SPIDER = 36;
	/** The Magma Cube Rider: both the cube and what rides it. */
	int MAGMA_RIDER = 37;
	/** The Lapis Zombie of the Deep Caverns. */
	int LAPIS = 38;
	/** The Redstone Piglin of the Deep Caverns. */
	int REDSTONE = 39;
	/** The Emerald Slime of the Deep Caverns. */
	int EMERALD = 40;
	/** The Miner Zombie and the Miner Skeleton, each drawn by its own renderer. */
	int MINER = 41;
	/** Two of the End: the Obsidian Defender, then the Seer. */
	int DEFENDER = 42;
	int SEER = 43;

	int sbbs$voidling();

	void sbbs$voidling(int kind);
}
