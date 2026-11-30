package giftshop.identity;

/** Matches the CHECK constraint on users.status. A disabled account cannot sign in. */
public enum AccountStatus {
    ACTIVE,
    DISABLED
}
