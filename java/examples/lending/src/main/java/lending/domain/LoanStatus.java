package lending.domain;

/** What people did with a loan. What the day makes of it is {@link LoanState}. */
public enum LoanStatus { RESERVED, LENT, RETURNED, CANCELLED }
