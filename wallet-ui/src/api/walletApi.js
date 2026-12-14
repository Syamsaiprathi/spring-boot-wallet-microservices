const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8085";

export async function fetchWallets(token) {
  const response = await fetch(`${API_BASE_URL}/api/v1/wallets`, {
    method: "GET",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
  });

  if (!response.ok) {
    throw new Error(`Failed to fetch wallets (${response.status})`);
  }
  return response.json();
}

export async function submitTransfer(token, { fromUserId, toUserId, amount, currency }) {
  const idempotencyKey = `ui-tx-${crypto.randomUUID()}`;

  const response = await fetch(`${API_BASE_URL}/api/v1/transactions/transfer`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
      "Idempotency-Key": idempotencyKey,
    },
    body: JSON.stringify({
      sourceWalletId: fromUserId,
      destinationWalletId: toUserId,
      amount: Number(amount),
      currency: currency || "USD",
    }),
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(errorText || `Transfer failed (${response.status})`);
  }
  return response.json();
}

// export async function fetchTransactions(token) {
//   const response = await fetch(`${API_BASE_URL}/api/v1/transactions`, {
//     method: "GET",
//     headers: {
//       Authorization: `Bearer ${token}`,
//       "Content-Type": "application/json",
//     },
//   });
//
//   if (!response.ok) {
//     throw new Error(`Failed to fetch transactions (${response.status})`);
//   }
//   return response.json();
// }

export async function fetchTransactions(token, params = {}) {
  const query = new URLSearchParams();

  if (params.walletId) query.set("walletId", params.walletId);
  if (params.status) query.set("status", params.status);
  if (params.fromDate) query.set("fromDate", new Date(params.fromDate).toISOString());
  if (params.toDate) {
    // Include the entire end day up to 23:59:59.999
    const end = new Date(params.toDate);
    end.setHours(23, 59, 59, 999);
    query.set("toDate", end.toISOString());
  }
  if (params.search?.trim()) query.set("search", params.search.trim());
  query.set("page", String(params.page ?? 0));
  query.set("size", String(params.size ?? 10));

  const response = await fetch(`${API_BASE_URL}/api/v1/transactions?${query.toString()}`, {
    headers: {
      Authorization: `Bearer ${token}`,
    },
  });

  if (!response.ok) {
    throw new Error(`Failed to fetch transactions (${response.status})`);
  }

  return response.json();
}

export async function reverseTransaction(token, transactionId) {
  const response = await fetch(
    `${API_BASE_URL}/api/v1/transactions/${transactionId}/reverse`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
      },
    }
  );

  if (!response.ok) {
    const errText = await response.text();
    throw new Error(errText || `Failed to reverse transaction (${response.status})`);
  }

  return response.json();
}