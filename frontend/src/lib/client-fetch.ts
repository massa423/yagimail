export class UnauthorizedError extends Error {
  constructor() {
    super('Unauthorized');
    this.name = 'UnauthorizedError';
  }
}

/**
 * fetch for browser-side API calls. A 401 means the session is gone (expired or
 * the user no longer exists), so it sends the user back to the login page.
 */
export async function clientFetch(
  input: string,
  init?: RequestInit,
): Promise<Response> {
  const res = await fetch(input, init);
  if (res.status === 401) {
    window.location.assign('/login');
    throw new UnauthorizedError();
  }
  return res;
}
