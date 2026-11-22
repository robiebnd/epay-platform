// Decimal-safe money for e-Pay clients.
//
// The API (E-Pay-Version 2026-11-01 and later) sends amounts as decimal strings such as "125.50".
// Never turn them into JavaScript numbers for arithmetic: binary floating point cannot represent
// most decimal fractions (0.1 + 0.2 !== 0.3). This module converts to integer minor units (cents)
// with BigInt, does the arithmetic there, and only formats for display at the edge.

export const API_VERSION = "2026-11-01";

/** A decimal amount as sent by the API, e.g. "125.50". */
export type Amount = string;

const MINOR_UNITS: Record<string, number> = { USD: 2, ZWG: 2, ZAR: 2, BWP: 2 };

export function minorUnits(currency: string): number {
  return MINOR_UNITS[currency?.toUpperCase()] ?? 2;
}

const DECIMAL = /^-?\d+(\.\d+)?$/;
const ZERO = BigInt(0);

/** 10^n as a BigInt, without the ** operator (which older compile targets turn into Math.pow). */
function pow10(n: number): bigint {
  let r = BigInt(1);
  for (let i = 0; i < n; i++) r = r * BigInt(10);
  return r;
}

/** Parses an API amount (string, or a legacy JSON number) into integer minor units. */
export function toMinor(value: Amount | number | null | undefined, currency = "USD"): bigint {
  if (value === null || value === undefined || value === "") return ZERO;
  const text = typeof value === "number" ? value.toFixed(minorUnits(currency)) : String(value).trim();
  if (!DECIMAL.test(text)) throw new Error(`Invalid amount: ${text}`);
  const negative = text.startsWith("-");
  const [whole, fraction = ""] = text.replace("-", "").split(".");
  const digits = minorUnits(currency);
  if (fraction.replace(/0+$/, "").length > digits) throw new Error(`Too many decimal places for ${currency}: ${text}`);
  const minor = BigInt(whole) * pow10(digits) + BigInt((fraction + "0".repeat(digits)).slice(0, digits) || "0");
  return negative ? -minor : minor;
}

/** Converts integer minor units back to a decimal string with the currency's precision. */
export function fromMinor(minor: bigint, currency = "USD"): Amount {
  const digits = minorUnits(currency);
  const negative = minor < ZERO;
  const abs = negative ? -minor : minor;
  const base = pow10(digits);
  const whole = (abs / base).toString();
  const fraction = digits === 0 ? "" : "." + (abs % base).toString().padStart(digits, "0");
  return (negative ? "-" : "") + whole + fraction;
}

export function sumAmounts(values: Array<Amount | number | null | undefined>, currency = "USD"): Amount {
  return fromMinor(values.reduce<bigint>((total, v) => total + toMinor(v, currency), ZERO), currency);
}

export function compareAmounts(a: Amount | number, b: Amount | number, currency = "USD"): number {
  const d = toMinor(a, currency) - toMinor(b, currency);
  return d === ZERO ? 0 : d > ZERO ? 1 : -1;
}

/**
 * Validates what a user typed: digits, at most the currency's decimal places, greater than zero.
 * Returns the normalised amount string to send to the API, or null if invalid.
 */
export function parseUserAmount(input: string, currency = "USD", max?: Amount): Amount | null {
  const text = (input ?? "").replace(/[,\s]/g, "");
  if (!/^\d+(\.\d+)?$/.test(text)) return null;
  let minor: bigint;
  try { minor = toMinor(text, currency); } catch { return null; }
  if (minor <= ZERO) return null;
  if (max !== undefined && minor > toMinor(max, currency)) return null;
  return fromMinor(minor, currency);
}

/** Formats an amount for display, e.g. "$1,250.50". Display only; never parse the result. */
export function formatMoney(value: Amount | number | null | undefined, currency = "USD"): string {
  const exact = fromMinor(toMinor(value ?? "0", currency), currency);
  const [whole, fraction] = exact.replace("-", "").split(".");
  const grouped = whole.replace(/\B(?=(\d{3})+(?!\d))/g, ",");
  const symbol = currency === "USD" ? "$" : currency === "ZWG" ? "ZiG " : currency + " ";
  return (exact.startsWith("-") ? "-" : "") + symbol + grouped + (fraction ? "." + fraction : "");
}
