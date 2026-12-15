package dev.rankedfsg.ranked;

/**
 * Ranked's standardized dragon perch and strafe (implemented by the dragon). Each vanilla 1-in-n roll multiplies the
 * chance of not having happened yet by (n-1)/n; it happens once that chance falls to a "luck" number drawn from a
 * stream (for perching, at least 0.1). Perch luck is redrawn when the dragon starts landing, strafe luck on a strafe.
 */
public interface DragonRolls {
	boolean rankedfsg$perch(int bound);

	boolean rankedfsg$strafe(int bound);
}
