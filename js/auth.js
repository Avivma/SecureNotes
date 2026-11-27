// Google sign-in for this tab. The access token is kept in memory only: it is
// never written to storage, and it is gone when the tab closes or is locked.

import { CLIENT_ID, SCOPE } from "./config.js";

let accessToken = null;
let tokenClient = null;
let pending = null;

export function getToken() {
  return accessToken;
}

export function forgetToken() {
  accessToken = null;
}

/**
 * Opens Google's sign-in popup. Must be called from a click, or the browser
 * blocks the popup. Resolves once Drive access is granted; rejects with a
 * message for the user otherwise.
 */
export function signIn() {
  return new Promise((resolve, reject) => {
    if (!window.google?.accounts?.oauth2) {
      reject(new Error("Google's sign-in did not load. Check the connection or an ad blocker, then reload the page."));
      return;
    }
    tokenClient ??= google.accounts.oauth2.initTokenClient({
      client_id: CLIENT_ID,
      scope: SCOPE,
      callback: (response) => finish(response),
      error_callback: (error) => settle(new Error(error.type === "popup_closed" ? "Sign-in was closed before it finished." : `Sign-in did not finish (${error.type}).`)),
    });
    pending = { resolve, reject };
    tokenClient.requestAccessToken();
  });
}

function finish(response) {
  if (response.error) {
    settle(new Error(`Google refused the sign-in: ${response.error_description ?? response.error}`));
  } else if (!google.accounts.oauth2.hasGrantedAllScopes(response, SCOPE)) {
    settle(new Error("Drive access was not granted. Sign in again and tick the Drive checkbox."));
  } else {
    accessToken = response.access_token;
    settle(null);
  }
}

function settle(error) {
  const waiting = pending;
  pending = null;
  if (!waiting) return;
  if (error) waiting.reject(error);
  else waiting.resolve();
}
