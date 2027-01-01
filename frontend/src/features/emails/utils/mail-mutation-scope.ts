// Mutations with this scope send their requests one at a time, in the order
// they were made (their optimistic updates still apply at once). Two quick star
// toggles on a mail would otherwise race, as the backend flips whatever flag
// it finds, and trashing a mail right after marking it read could overtake the
// read change, which would then fail on a mail that has gone
export const MAIL_MUTATION_SCOPE = { id: 'mail' };
