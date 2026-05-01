package net.ppekkungz;

public class BorderPhase {
    private final double borderSize;
    private final int durationSec;
    private final int shrinkSpeedSec;
    private final double randomRadius;
    private final int warnSec;

    public BorderPhase(double borderSize, int durationSec,
                       int shrinkSpeedSec, double randomRadius, int warnSec) {
        this.borderSize = borderSize;
        this.durationSec = durationSec;
        this.shrinkSpeedSec = shrinkSpeedSec;
        this.randomRadius = randomRadius;
        this.warnSec = warnSec;
    }

    public double getBorderSize()    { return borderSize; }
    public int getDurationSec()      { return durationSec; }
    public int getShrinkSpeedSec()   { return shrinkSpeedSec; }
    public double getRandomRadius()  { return randomRadius; }
    public int getWarnSec()          { return warnSec; }
}