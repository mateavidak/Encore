const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {onRequest} = require("firebase-functions/v2/https");
const {defineSecret} = require("firebase-functions/params");
const {initializeApp} = require("firebase-admin/app");
const {getFirestore, FieldValue} = require("firebase-admin/firestore");
const Stripe = require("stripe");

initializeApp();

const db = getFirestore();
const stripeSecretKey = defineSecret("STRIPE_SECRET_KEY");
const stripePublishableKey = defineSecret("STRIPE_PUBLISHABLE_KEY");
const stripeWebhookSecret = defineSecret("STRIPE_WEBHOOK_SECRET");
const region = "europe-west1";

function isLocalDemo() {
  return process.env.FUNCTIONS_EMULATOR === "true";
}

function stripeClient() {
  const key = stripeSecretKey.value();
  if (!key.startsWith("sk_test_")) {
    throw new HttpsError("failed-precondition", "Stripe test key is not configured.");
  }
  return new Stripe(key);
}

function requireUser(request) {
  if (!request.auth) throw new HttpsError("unauthenticated", "Sign in before purchasing tickets.");
  return request.auth.uid;
}

function cleanId(value, name) {
  const text = String(value || "").trim();
  if (!/^[A-Za-z0-9_-]{8,128}$/.test(text)) {
    throw new HttpsError("invalid-argument", `${name} is invalid.`);
  }
  return text;
}

function number(value) {
  const parsed = Number(String(value == null ? "" : value).replace(/\s/g, "").replace(",", "."));
  return Number.isFinite(parsed) ? parsed : 0;
}

function seatLabel(index) {
  return `R${Math.floor(index / 16) + 1}-S${index % 16 + 1}`;
}

function zonesFor(capacity) {
  const rows = Math.max(1, Math.ceil(capacity / 16));
  const zones = [{key: "vip", startRow: 1, endRow: Math.min(10, rows)}];
  if (rows <= 10) return zones;
  zones.push({key: "parter", startRow: 11, endRow: Math.min(30, rows)});
  if (rows <= 30) return zones;
  const balconyStart = Math.max(31, rows - 19);
  let start = 31;
  let zoneNumber = 1;
  while (start < balconyStart) {
    const end = Math.min(start + 19, balconyStart - 1);
    zones.push({key: `zone_${zoneNumber++}`, startRow: start, endRow: end});
    start = end + 1;
  }
  zones.push({key: "balcony", startRow: balconyStart, endRow: rows});
  return zones;
}

function priceForSeat(index, tickets, capacity) {
  const row = Math.floor(index / 16) + 1;
  const zones = Array.isArray(tickets.zoneDefinitions) && tickets.zoneDefinitions.length
    ? tickets.zoneDefinitions
    : zonesFor(capacity);
  const zone = zones.find((item) => row >= Number(item.startRow) && row <= Number(item.endRow));
  if (!zone) throw new HttpsError("failed-precondition", "Seat zone is not configured.");
  const prices = tickets.zonePrices || {};
  let value = prices[zone.key];
  if (value == null && String(zone.key).startsWith("zone_")) value = prices.parter;
  if (value == null) value = prices[String(zone.key).toLowerCase()];
  const price = number(value);
  if (price <= 0) throw new HttpsError("failed-precondition", "Seat price is not configured.");
  return price;
}

function buildOrder(event, data) {
  if (!event || event.status !== "published" || (event.saleStatus && event.saleStatus !== "active")) {
    throw new HttpsError("failed-precondition", "EVENT_UNAVAILABLE");
  }
  const tickets = event.tickets || {};
  const capacity = Math.max(0, Number(event.venueCapacity || tickets.capacity || 0));
  const sold = Math.max(0, Number(event.soldTickets || 0));
  if (tickets.mode === "standing") {
    const quantity = Math.trunc(Number(data.quantity));
    const unitPrice = number(tickets.price);
    if (quantity < 1 || quantity > 20) throw new HttpsError("invalid-argument", "Invalid ticket quantity.");
    if (unitPrice <= 0) throw new HttpsError("failed-precondition", "Ticket price is not configured.");
    if (capacity && sold + quantity > capacity) throw new HttpsError("aborted", "SOLD_OUT");
    return {mode: "standing", quantity, unitPrice, totalPrice: unitPrice * quantity, seats: []};
  }
  if (tickets.mode !== "seated") throw new HttpsError("failed-precondition", "Invalid ticket mode.");
  const seats = [...new Set((Array.isArray(data.selectedSeats) ? data.selectedSeats : [])
    .map(Number).filter(Number.isInteger))].sort((a, b) => a - b);
  if (!seats.length || seats.length > 20 || seats.some((seat) => seat < 0 || (capacity && seat >= capacity))) {
    throw new HttpsError("invalid-argument", "Invalid seat selection.");
  }
  const occupied = new Set((event.occupiedSeats || []).map((seat) => typeof seat === "number" ? seat : String(seat)));
  if (seats.some((seat) => occupied.has(seat) || occupied.has(seatLabel(seat)))) {
    throw new HttpsError("aborted", "SEAT_ALREADY_TAKEN");
  }
  if (capacity && sold + seats.length > capacity) throw new HttpsError("aborted", "SOLD_OUT");
  return {
    mode: "seated",
    quantity: seats.length,
    totalPrice: seats.reduce((sum, seat) => sum + priceForSeat(seat, tickets, capacity), 0),
    seats,
  };
}

exports.createStripePayment = onCall(
  {region, secrets: [stripeSecretKey, stripePublishableKey], enforceAppCheck: false},
  async (request) => {
    const uid = request.auth ? request.auth.uid
      : (isLocalDemo() ? cleanId(request.data.userId, "userId") : requireUser(request));
    const eventId = cleanId(request.data.eventId, "eventId");
    const purchaseRequestId = cleanId(request.data.purchaseRequestId, "purchaseRequestId");
    if (isLocalDemo()) {
      const totalPrice = number(request.data.totalPrice);
      const amount = Math.round(totalPrice * 100);
      if (amount < 50) throw new HttpsError("invalid-argument", "Invalid test payment amount.");
      const stripe = stripeClient();
      const intent = await stripe.paymentIntents.create({
        amount,
        currency: "rsd",
        automatic_payment_methods: {enabled: true},
        description: `Evently local test purchase: ${eventId}`,
        metadata: {uid, eventId, purchaseRequestId, localDemo: "true"},
      }, {idempotencyKey: `${uid}_${purchaseRequestId}`});
      const publishableKey = stripePublishableKey.value();
      if (!publishableKey.startsWith("pk_test_")) {
        throw new HttpsError("failed-precondition", "Stripe test publishable key is not configured.");
      }
      return {clientSecret: intent.client_secret, paymentIntentId: intent.id, publishableKey, localDemo: true};
    }
    const eventSnapshot = await db.collection("events").doc(eventId).get();
    if (!eventSnapshot.exists) throw new HttpsError("not-found", "Event was not found.");
    const order = buildOrder(eventSnapshot.data(), request.data);
    const amount = Math.round(order.totalPrice * 100);
    if (amount < 50) throw new HttpsError("failed-precondition", "Payment amount is too small.");

    const stripe = stripeClient();
    const intent = await stripe.paymentIntents.create({
      amount,
      currency: "rsd",
      automatic_payment_methods: {enabled: true},
      description: `Evently test purchase: ${eventSnapshot.data().title || eventId}`,
      metadata: {uid, eventId, purchaseRequestId},
    }, {idempotencyKey: `${uid}_${purchaseRequestId}`});

    await db.collection("pendingPurchases").doc(`${uid}_${purchaseRequestId}`).set({
      uid,
      eventId,
      purchaseRequestId,
      paymentIntentId: intent.id,
      amount,
      currency: "rsd",
      order,
      status: "awaiting_payment",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    }, {merge: true});

    const publishableKey = stripePublishableKey.value();
    if (!publishableKey.startsWith("pk_test_")) {
      throw new HttpsError("failed-precondition", "Stripe test publishable key is not configured.");
    }
    return {clientSecret: intent.client_secret, paymentIntentId: intent.id, publishableKey};
  },
);

async function finalizePayment(paymentIntentId, expectedUid) {
  const stripe = stripeClient();
  const intent = await stripe.paymentIntents.retrieve(paymentIntentId);
  if (intent.status !== "succeeded") throw new HttpsError("failed-precondition", "Payment is not complete.");
  const uid = intent.metadata.uid;
  if (!uid || (expectedUid && uid !== expectedUid)) throw new HttpsError("permission-denied", "Payment owner mismatch.");
  if (isLocalDemo() && intent.metadata.localDemo === "true") {
    return {localDemo: true, paymentIntentId: intent.id};
  }
  const purchaseRequestId = intent.metadata.purchaseRequestId;
  const eventId = intent.metadata.eventId;
  const pendingRef = db.collection("pendingPurchases").doc(`${uid}_${purchaseRequestId}`);
  const ticketRef = db.collection("tickets").doc(`${uid}_${purchaseRequestId}`);
  const eventRef = db.collection("events").doc(eventId);

  await db.runTransaction(async (transaction) => {
    const [pendingSnapshot, ticketSnapshot, eventSnapshot] = await Promise.all([
      transaction.get(pendingRef), transaction.get(ticketRef), transaction.get(eventRef),
    ]);
    if (ticketSnapshot.exists) return;
    if (!pendingSnapshot.exists || pendingSnapshot.data().paymentIntentId !== intent.id) {
      throw new HttpsError("failed-precondition", "Purchase record was not found.");
    }
    const pending = pendingSnapshot.data();
    if (Number(pending.amount) !== intent.amount || intent.currency !== "rsd") {
      throw new HttpsError("failed-precondition", "Payment amount mismatch.");
    }
    const event = eventSnapshot.data();
    const order = buildOrder(event, {
      quantity: pending.order.quantity,
      selectedSeats: pending.order.seats,
    });
    if (Math.round(order.totalPrice * 100) !== intent.amount) {
      throw new HttpsError("failed-precondition", "Ticket price changed.");
    }
    const labels = order.seats.map(seatLabel);
    const descriptions = order.seats.map((seat) => `Red ${Math.floor(seat / 16) + 1}, sedište ${seat % 16 + 1}`);
    const ticket = {
      purchaseRequestId,
      userId: uid,
      eventId,
      eventTitle: event.title || "Događaj",
      eventDate: event.date || "",
      eventTime: event.time || "",
      venueName: event.venueName || "",
      quantity: order.quantity,
      totalPrice: order.totalPrice,
      status: "active",
      paymentProvider: "stripe_test",
      stripePaymentIntentId: intent.id,
      paymentStatus: "paid",
      purchasedAt: FieldValue.serverTimestamp(),
    };
    const updates = {soldTickets: Math.max(0, Number(event.soldTickets || 0)) + order.quantity, updatedAt: FieldValue.serverTimestamp()};
    if (order.mode === "standing") ticket.unitPrice = order.unitPrice;
    else {
      ticket.seatLabels = labels;
      ticket.seatDescriptions = descriptions;
      updates.occupiedSeats = [...(event.occupiedSeats || []), ...labels];
    }
    transaction.update(eventRef, updates);
    transaction.create(ticketRef, ticket);
    transaction.set(pendingRef, {status: "completed", updatedAt: FieldValue.serverTimestamp()}, {merge: true});
  });
  return {ticketId: `${uid}_${purchaseRequestId}`};
}

exports.finalizeStripePayment = onCall(
  {region, secrets: [stripeSecretKey], enforceAppCheck: false},
  async (request) => {
    const uid = request.auth ? request.auth.uid
      : (isLocalDemo() ? cleanId(request.data.userId, "userId") : requireUser(request));
    const paymentIntentId = cleanId(request.data.paymentIntentId, "paymentIntentId");
    return finalizePayment(paymentIntentId, uid);
  },
);

exports.stripeWebhook = onRequest(
  {region, secrets: [stripeSecretKey, stripeWebhookSecret]},
  async (request, response) => {
    try {
      const event = stripeClient().webhooks.constructEvent(
        request.rawBody,
        request.headers["stripe-signature"],
        stripeWebhookSecret.value(),
      );
      if (event.type === "payment_intent.succeeded") await finalizePayment(event.data.object.id);
      response.status(200).send("ok");
    } catch (error) {
      console.error("Stripe webhook failed", error);
      response.status(400).send("invalid webhook");
    }
  },
);
