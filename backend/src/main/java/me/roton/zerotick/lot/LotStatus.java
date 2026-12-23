package me.roton.zerotick.lot;

public enum LotStatus {
    DRAFT, LISTED, PRE_BIDDING, LIVE, ON_APPROVAL, SOLD, PAID, NOT_SOLD, CANCELED;

    public boolean canMoveTo(LotStatus next) {
        return switch (this) {
            case DRAFT, NOT_SOLD -> next == LISTED;
            case LISTED -> next == PRE_BIDDING || next == CANCELED;
            case PRE_BIDDING -> next == LIVE || next == CANCELED || next == LISTED;
            case LIVE -> next == SOLD || next == ON_APPROVAL || next == NOT_SOLD;
            case ON_APPROVAL -> next == SOLD || next == NOT_SOLD;
            case SOLD -> next == PAID;
            case PAID, CANCELED -> false;
        };
    }
}
