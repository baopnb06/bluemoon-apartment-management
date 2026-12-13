/**
 * Some legacy DTOs serialize Java Long IDs as JSON numbers. Keep oversized
 * integer tokens as strings before JavaScript rounds them. Quoted text and
 * decimal or exponential values retain their usual JSON representation.
 */
export function parseBusinessJson(source: string): unknown {
  const tokens = /"(?:[^"\\]|\\.)*"|(-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)/g
  return JSON.parse(source.replace(tokens, (token, numeric?: string) =>
    numeric && /^-?\d+$/.test(numeric) && !Number.isSafeInteger(Number(numeric)) ? JSON.stringify(numeric) : token
  ))
}

export async function readBusinessJson(response: Response) {
  return parseBusinessJson(await response.text())
}
