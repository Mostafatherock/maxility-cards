/**
 * Google Play purchase checks (Google Play Developer API). The functions' service account must be
 * invited in Play Console (Users and permissions) with "View financial data" and
 * "Manage orders and subscriptions". Kept behind an interface so tests can use a fake.
 */
import { google } from "googleapis";
import { PACKAGE_NAME } from "./config";

export interface OneTimePurchase {
  /** 0 = purchased, 1 = cancelled, 2 = pending. */
  purchaseState: number;
  /** 0 = not consumed yet, 1 = consumed. */
  consumptionState: number;
  quantity: number;
  /** The order id the app passed in (obfuscatedProfileId) when it started the purchase. */
  obfuscatedExternalProfileId?: string;
  orderId?: string;
}

export interface SubscriptionPurchase {
  /** e.g. SUBSCRIPTION_STATE_ACTIVE, SUBSCRIPTION_STATE_EXPIRED … */
  state: string;
  productIds: string[];
}

export interface PlayVerifier {
  getProduct(productId: string, token: string): Promise<OneTimePurchase>;
  consume(productId: string, token: string): Promise<void>;
  getSubscription(token: string): Promise<SubscriptionPurchase>;
}

export class GooglePlayVerifier implements PlayVerifier {
  private api = google.androidpublisher({
    version: "v3",
    auth: new google.auth.GoogleAuth({ scopes: ["https://www.googleapis.com/auth/androidpublisher"] }),
  });

  async getProduct(productId: string, token: string): Promise<OneTimePurchase> {
    const r = await this.api.purchases.products.get({ packageName: PACKAGE_NAME, productId, token });
    return {
      purchaseState: r.data.purchaseState ?? 1,
      consumptionState: r.data.consumptionState ?? 0,
      quantity: r.data.quantity ?? 1,
      obfuscatedExternalProfileId: r.data.obfuscatedExternalProfileId ?? undefined,
      orderId: r.data.orderId ?? undefined,
    };
  }

  async consume(productId: string, token: string): Promise<void> {
    await this.api.purchases.products.consume({ packageName: PACKAGE_NAME, productId, token });
  }

  async getSubscription(token: string): Promise<SubscriptionPurchase> {
    const r = await this.api.purchases.subscriptionsv2.get({ packageName: PACKAGE_NAME, token });
    return {
      state: r.data.subscriptionState ?? "SUBSCRIPTION_STATE_UNSPECIFIED",
      productIds: (r.data.lineItems ?? []).map((l) => l.productId ?? "").filter(Boolean),
    };
  }
}
