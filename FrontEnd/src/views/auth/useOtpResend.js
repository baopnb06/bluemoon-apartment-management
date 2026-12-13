import { useEffect, useState } from 'react';

const RESEND_DELAY = 60_000;

export default function useOtpResend(initialRequestAt) {
  const [requestedAt, setRequestedAt] = useState(initialRequestAt ?? 0);
  const [now, setNow] = useState(Date.now);
  const seconds = Math.max(0, Math.ceil((requestedAt + RESEND_DELAY - now) / 1000));

  useEffect(() => {
    if (requestedAt + RESEND_DELAY <= Date.now()) return undefined;
    const timer = setInterval(() => {
      const timestamp = Date.now();
      setNow(timestamp);
      if (timestamp >= requestedAt + RESEND_DELAY) clearInterval(timer);
    }, 1000);
    return () => clearInterval(timer);
  }, [requestedAt]);

  function startCooldown() {
    const timestamp = Date.now();
    setRequestedAt(timestamp);
    setNow(timestamp);
  }

  return { seconds, startCooldown };
}
