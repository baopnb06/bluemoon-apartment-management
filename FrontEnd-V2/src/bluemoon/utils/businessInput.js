export const nameValue = (value) => String(value ?? '').replace(/\s+/gu, ' ').trim();
export const validName = (value) => /^(?:\p{L}[\p{L}\p{M}]*)(?:[ '’\p{Pd}]\p{L}[\p{L}\p{M}]*)*$/u.test(nameValue(value))
  && nameValue(value).length <= 120;
export const emailValue = (value) => String(value ?? '').trim();
export const validEmail = (value) => !value || /^[^\s@]+@[^\s@]+\.[^\s@]+$/u.test(value);

export function phoneValue(input, allowLandline = true) {
  const value = String(input ?? '').trim();
  if (!value) return '';
  if (!/^(?:\+84|0)[0-9]+(?:[ .-]+[0-9]+)*$/u.test(value)) return null;
  const digits = value.replace(/[ .-]/g, '').replace(/^\+84/, '0');
  return /^0[35789][0-9]{8}$/.test(digits) || (allowLandline && /^02[0-9]{9}$/.test(digits)) ? digits : null;
}

export const codes = {
  apartment: /^(?=.{1,50}$)[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*$/,
  room: /^[A-Za-z0-9]+(?:[-_][A-Za-z0-9]+)*$/,
  household: /^[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*$/,
  username: /^[A-Za-z0-9][A-Za-z0-9._-]{0,254}$/,
};

export const validCount = (value, min = 0, max = 2147483647) =>
  /^[0-9]+$/.test(String(value).trim()) && Number(value) >= min && Number(value) <= max;

export const apartmentFloorError = (value) =>
  validCount(value, 1, 30) ? '' : 'Số tầng phải là số nguyên từ 1 đến 30.';

export const validArea = (value, min) =>
  /^[0-9]+(?:\.[0-9]{1,2})?$/.test(String(value).trim()) && Number(value) >= min && Number(value) <= 99999999.99;

export const validInterval = (start, end) => Boolean(start) && (!end || start < end);
export const validPassword = (value) => typeof value === 'string' && value.length >= 8 && value.length <= 16
  && /[A-Z]/.test(value) && /[a-z]/.test(value) && /[0-9]/.test(value)
  && /[!-/:-@[-`{-~]/.test(value) && !/\s/.test(value);
