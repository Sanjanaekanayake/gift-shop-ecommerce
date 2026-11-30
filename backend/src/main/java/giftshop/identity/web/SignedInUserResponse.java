package giftshop.identity.web;

import giftshop.identity.UserAccount;

import java.util.UUID;

record SignedInUserResponse(UUID id, String email, String firstName, String lastName, String role) {

    static SignedInUserResponse from(UserAccount account) {
        return new SignedInUserResponse(account.getId(), account.getEmail(), account.getFirstName(),
                account.getLastName(), account.getRole().name());
    }
}
