package com.alvarotc.sleepnfc;

interface IUserService {
    /** Shizuku requires destroy() at this transaction code. */
    void destroy() = 16777114;

    /** Runs `pm suspend/unsuspend --user 0` per package. Returns the packages that failed. */
    String[] setSuspended(in String[] packages, boolean suspended) = 1;

    /** Runs `pm disable-user --user 0` / `pm enable --user 0` per package. Returns the packages that failed. */
    String[] setEnabled(in String[] packages, boolean enabled) = 2;
}
