export const VIET_QR_ACCOUNT = Object.freeze({
  bankId: 'VCB',
  bankName: 'Vietcombank (Ngân hàng TMCP Ngoại thương Việt Nam)',
  accountNo: '1051063918',
  accountName: 'NGO MINH HIEU',
  template: 'compact2',
});

const removeDiacritics = (value) => String(value ?? '')
  .normalize('NFD')
  .replace(/[\u0300-\u036f]/g, '')
  .replace(/đ/gi, 'd');

const cleanToken = (value, fallback) => removeDiacritics(value)
  .toUpperCase()
  .replace(/[^A-Z0-9]+/g, '') || fallback;

export function buildVietQrTransferInfo(apartmentNumber, paymentReference) {
  const apartment = cleanToken(apartmentNumber, 'CANHO');
  const reference = cleanToken(paymentReference, 'PAYMENT');
  return `BLUEMOON ${apartment} ${reference}`.slice(0, 50).trim();
}

export function buildVietQrImageUrl(amount, apartmentNumber, paymentReference) {
  const numericAmount = Number(amount);
  if (!Number.isFinite(numericAmount) || numericAmount <= 0) {
    throw new Error('Số tiền QR phải lớn hơn 0.');
  }
  const roundedAmount = Math.round(numericAmount);
  if (!Number.isSafeInteger(roundedAmount)) {
    throw new Error('Số tiền QR vượt giới hạn an toàn.');
  }
  const addInfo = buildVietQrTransferInfo(apartmentNumber, paymentReference);
  const params = new URLSearchParams({
    amount: String(roundedAmount),
    addInfo,
    accountName: VIET_QR_ACCOUNT.accountName,
  });
  return `https://img.vietqr.io/image/${VIET_QR_ACCOUNT.bankId}-${VIET_QR_ACCOUNT.accountNo}-${VIET_QR_ACCOUNT.template}.png?${params.toString()}`;
}
