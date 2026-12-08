export const clerkPublishableKey = (import.meta.env.VITE_CLERK_PUBLISHABLE_KEY ?? "").trim();

export const isClerkEnabled = clerkPublishableKey.length > 0;

export const CLERK_OAUTH_RETURN_TO_KEY = "clerk_oauth_return_to";
export const CLERK_OAUTH_SAVE_PROPERTY_KEY = "clerk_oauth_save_property";
