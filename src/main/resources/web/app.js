/* AeroReserve browser console — thin client over the shared JSON API. */
(() => {
  "use strict";

  const state = {
    user: null,
    locations: [],
    addons: [],
    view: "search",
    adminTab: "overview",
    wizard: null,
  };

  const $ = (selector, root = document) => root.querySelector(selector);
  const $$ = (selector, root = document) => Array.from(root.querySelectorAll(selector));

  const money = (value) => {
    const number = Number(value || 0);
    return "₹" + number.toLocaleString("en-IN", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
  };

  const escapeHtml = (value) => String(value == null ? "" : value)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;").replace(/'/g, "&#39;");

  const dateInputValue = (date) => {
    const copy = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
    return copy.toISOString().slice(0, 10);
  };

  async function api(path, options = {}) {
    const config = { headers: {}, ...options };
    if (config.body && typeof config.body !== "string") {
      config.headers["Content-Type"] = "application/json";
      config.body = JSON.stringify(config.body);
    }
    const response = await fetch("/api" + path, config);
    const contentType = response.headers.get("Content-Type") || "";
    if (contentType.includes("application/json")) {
      const payload = await response.json();
      if (!response.ok) {
        const error = new Error(payload.error || "Request failed.");
        error.status = response.status;
        error.payload = payload;
        throw error;
      }
      return payload;
    }
    if (!response.ok) {
      throw new Error("Request failed (" + response.status + ").");
    }
    return response;
  }

  function toast(message, type = "success") {
    const node = document.createElement("div");
    node.className = "toast " + type;
    node.textContent = message;
    $("#toastRoot").appendChild(node);
    setTimeout(() => node.remove(), 4200);
  }

  function showError(target, message) {
    const node = typeof target === "string" ? $(target) : target;
    if (!node) return;
    node.textContent = message;
    node.classList.add("visible");
  }

  function clearError(target) {
    const node = typeof target === "string" ? $(target) : target;
    if (node) {
      node.textContent = "";
      node.classList.remove("visible");
    }
  }

  function initials(user) {
    if (!user) return "?";
    if (user.initials) return user.initials;
    return (user.fullName || "?").split(/\s+/).map(part => part[0]).join("").slice(0, 2).toUpperCase();
  }

  // ------------------------------------------------------------------ auth

  function switchAuthTab(tab) {
    $$(".auth-tab").forEach(button => button.classList.toggle("active", button.dataset.authTab === tab));
    $("#loginForm").classList.toggle("hidden", tab !== "login");
    $("#registerForm").classList.toggle("hidden", tab !== "register");
  }

  async function signIn(email, password) {
    const user = (await api("/login", { method: "POST", body: { email, password } })).user;
    await startSession(user);
  }

  async function startSession(user) {
    state.user = user;
    $("#loginView").classList.add("hidden");
    $("#appView").classList.remove("hidden");
    $("#userName").textContent = user.fullName;
    $("#userRole").textContent = user.roleLabel;
    $("#userAvatar").textContent = initials(user);
    $("#adminNav").classList.toggle("hidden", !user.admin);
    await loadReferenceData();
    navigate("search");
  }

  async function loadReferenceData() {
    const [locations, addons] = await Promise.all([api("/locations"), api("/addons")]);
    state.locations = locations;
    state.addons = addons;
    fillAirportSelects();
  }

  function fillAirportSelects() {
    const origin = $("#originSelect");
    const destination = $("#destinationSelect");
    origin.innerHTML = state.locations.map(location =>
      `<option value="${location.id}">${escapeHtml(location.city)} (${escapeHtml(location.code)})</option>`).join("");
    destination.innerHTML = origin.innerHTML;
    // Start on a route that is part of the seeded schedule so the first search succeeds.
    const preferredOrigin = state.locations.find(location => location.code === "BOM");
    const preferredDestination = state.locations.find(location => location.code === "DEL");
    if (preferredOrigin) origin.value = String(preferredOrigin.id);
    if (preferredDestination) destination.value = String(preferredDestination.id);
    else if (state.locations.length > 1) destination.value = String(state.locations[1].id);
    $("#dateInput").value = dateInputValue(new Date(Date.now() + 86400000));
    $("#dateInput").min = dateInputValue(new Date());
    $("#passengerSelect").innerHTML = Array.from({ length: 9 }, (_, index) =>
      `<option value="${index + 1}">${index + 1} passenger${index ? "s" : ""}</option>`).join("");
  }

  async function restoreSession() {
    try {
      const me = await api("/me");
      await startSession(me.user);
      return true;
    } catch (error) {
      if (error.status !== 401) console.error(error);
      return false;
    }
  }

  // ------------------------------------------------------------------ navigation

  function navigate(view) {
    state.view = view;
    $$(".nav-link").forEach(button => button.classList.toggle("active", button.dataset.nav === view));
    $$(".view").forEach(section => section.classList.add("hidden"));
    if (view === "search") {
      $("#searchView").classList.remove("hidden");
      if (!state.locations.length) return;
      loadUpcoming();
    } else if (view === "bookings") {
      $("#bookingsView").classList.remove("hidden");
      loadBookings();
    } else if (view === "admin") {
      $("#adminView").classList.remove("hidden");
      renderAdmin();
    }
  }

  // ------------------------------------------------------------------ flights

  function flightCard(flight) {
    const seatsClass = flight.lowAvailability ? "low" : "";
    return `
      <article class="flight-card">
        <div class="airline-block">
          <div class="airline-badge">✈</div>
          <div>
            <div class="airline-name">${escapeHtml(flight.airline)}</div>
            <div class="flight-meta">${escapeHtml(flight.flightNumber)} · ${escapeHtml(flight.airline)}</div>
            <div class="flight-tags">
              <span class="tag blue">${escapeHtml(flight.departureLabel)}</span>
              <span class="tag">${flight.availableSeats} seats left</span>
            </div>
          </div>
        </div>
        <div class="flight-times">
          <div class="time-block">
            <div class="clock">${escapeHtml(flight.departureClock)}</div>
            <div class="airport">${escapeHtml(flight.originCode)}</div>
          </div>
          <div class="route-line">
            <span class="line"></span>
            <span class="duration">${escapeHtml(flight.durationLabel)}</span>
            <span class="line"></span>
          </div>
          <div class="time-block">
            <div class="clock">${escapeHtml(flight.arrivalClock)}</div>
            <div class="airport">${escapeHtml(flight.destinationCode)}</div>
          </div>
        </div>
        <div class="flight-price">
          <div class="price">${money(flight.basePrice)}</div>
          <div class="price-note">Economy · per traveller</div>
          <div class="seats-left ${seatsClass}">${flight.availableSeats} of ${flight.totalSeats} available</div>
        </div>
        <div class="flight-actions">
          <button class="btn btn-primary btn-small" data-book="${flight.id}" type="button">Select flight</button>
          <button class="btn btn-ghost btn-small" data-details="${flight.id}" type="button">Flight details</button>
        </div>
      </article>`;
  }

  function renderFlights(list, title, subtitle) {
    $("#resultsTitle").textContent = title;
    $("#resultsSubtitle").textContent = subtitle;
    const container = $("#resultsList");
    if (!list.length) {
      container.innerHTML = `<div class="empty-state"><strong>No flights found</strong>
        Try another route or date. The demo schedule covers today and the next six days.</div>`;
      return;
    }
    container.innerHTML = list.map(flightCard).join("");
    $$("[data-book]", container).forEach(button =>
      button.addEventListener("click", () => openWizard(Number(button.dataset.book))));
    $$("[data-details]", container).forEach(button =>
      button.addEventListener("click", () => showFlightDetails(Number(button.dataset.details))));
  }

  async function loadUpcoming() {
    $("#resultsList").innerHTML = `<div class="loading">Loading upcoming flights…</div>`;
    try {
      const flights = await api("/upcoming?limit=8");
      renderFlights(flights, "Upcoming departures", "Popular routes departing soon");
    } catch (error) {
      $("#resultsList").innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  async function runSearch(event) {
    event.preventDefault();
    const originId = $("#originSelect").value;
    const destinationId = $("#destinationSelect").value;
    if (originId === destinationId) {
      toast("Choose two different airports.", "error");
      return;
    }
    const params = new URLSearchParams({
      originId,
      destinationId,
      date: $("#dateInput").value,
      passengers: $("#passengerSelect").value,
    });
    $("#resultsList").innerHTML = `<div class="loading">Searching flights…</div>`;
    try {
      const flights = await api("/search?" + params.toString());
      const origin = state.locations.find(location => String(location.id) === String(originId));
      const destination = state.locations.find(location => String(location.id) === String(destinationId));
      renderFlights(flights, `${origin.city} → ${destination.city}`,
        `${flights.length} departure${flights.length === 1 ? "" : "s"} on ${$("#dateInput").value} · ${$("#passengerSelect").value} passenger(s)`);
    } catch (error) {
      $("#resultsList").innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  async function showFlightDetails(id) {
    try {
      const flight = await api("/flights/" + id);
      openModal(`Flight ${escapeHtml(flight.flightNumber)}`, `${escapeHtml(flight.route)} · ${escapeHtml(flight.departureLabel)}`, `
        <div class="detail-grid">
          <div class="detail-panel">
            <h3>Itinerary</h3>
            <div class="kv"><span>Route</span><span>${escapeHtml(flight.route)}</span></div>
            <div class="kv"><span>Departure</span><span>${escapeHtml(flight.departureLabel)}, ${escapeHtml(flight.departureClock)}</span></div>
            <div class="kv"><span>Arrival</span><span>${escapeHtml(flight.arrivalClock)}${flight.arrivesNextDay ? " (+1 day)" : ""}</span></div>
            <div class="kv"><span>Duration</span><span>${escapeHtml(flight.durationLabel)}</span></div>
          </div>
          <div class="detail-panel">
            <h3>Fares &amp; capacity</h3>
            <div class="kv"><span>Economy</span><span>${money(flight.basePrice)}</span></div>
            <div class="kv"><span>Business</span><span>${money(flight.businessPrice)}</span></div>
            <div class="kv"><span>Business seats</span><span>${flight.businessSeats}</span></div>
            <div class="kv"><span>Economy seats</span><span>${flight.economySeats}</span></div>
          </div>
        </div>`, [{ label: "Back", className: "btn btn-ghost", action: closeModal }]);
    } catch (error) {
      toast(error.message, "error");
    }
  }

  // ------------------------------------------------------------------ modal helpers

  function openModal(title, subtitle, bodyHtml, buttons = [], options = {}) {
    closeModal();
    const root = $("#modalRoot");
    root.innerHTML = `
      <div class="modal-backdrop">
        <div class="modal ${options.narrow ? "narrow" : ""}" role="dialog" aria-modal="true">
          <div class="modal-head">
            <div><h2>${title}</h2><p>${subtitle || ""}</p></div>
            <button class="modal-close" type="button" data-close-modal aria-label="Close">✕</button>
          </div>
          ${options.steps ? options.steps : ""}
          <div class="modal-body">${bodyHtml}</div>
          <div class="modal-foot">
            <span class="inline-note" id="modalNote">${options.note || ""}</span>
            <div class="right" id="modalButtons"></div>
          </div>
        </div>
      </div>`;
    const buttonHost = $("#modalButtons");
    buttons.forEach(button => {
      const node = document.createElement("button");
      node.type = "button";
      node.className = button.className || "btn btn-secondary";
      node.textContent = button.label;
      if (button.disabled) node.disabled = true;
      node.addEventListener("click", button.action);
      buttonHost.appendChild(node);
    });
    $("[data-close-modal]", root).addEventListener("click", closeModal);
    return root;
  }

  function closeModal() {
    $("#modalRoot").innerHTML = "";
  }

  // ------------------------------------------------------------------ booking wizard

  const STEPS = ["Passengers", "Seats", "Extras", "Review", "Payment"];

  function stepIndicator(active) {
    return `<div class="step-indicator">${STEPS.map((label, index) => `
      <div class="step-item ${index === active ? "active" : ""} ${index < active ? "done" : ""}">
        <span class="num">${index < active ? "✓" : index + 1}</span><span>${label}</span>
      </div>${index < STEPS.length - 1 ? '<span class="step-sep"></span>' : ""}`).join("")}</div>`;
  }

  async function openWizard(flightId) {
    try {
      const flight = await api("/flights/" + flightId);
      state.wizard = {
        flight,
        step: 0,
        passengerCount: Number($("#passengerSelect").value) || 1,
        passengers: [],
        seatIds: [],
        addOnIds: [],
        contactEmail: state.user.email,
        contactPhone: state.user.phone,
        pendingBookingId: null,
        declined: null,
      };
      for (let index = 0; index < state.wizard.passengerCount; index += 1) {
        state.wizard.passengers.push(index === 0
          ? { fullName: state.user.fullName, age: 30, gender: "OTHER", email: state.user.email, phone: state.user.phone, passportNumber: "" }
          : { fullName: "", age: 30, gender: "OTHER", email: state.user.email, phone: state.user.phone, passportNumber: "" });
      }
      renderWizard();
    } catch (error) {
      toast(error.message, "error");
    }
  }

  function wizardShell(bodyHtml, buttons, note) {
    const wizard = state.wizard;
    openModal(`Book ${escapeHtml(wizard.flight.flightNumber)} · ${escapeHtml(wizard.flight.routeCodes)}`,
      `${escapeHtml(wizard.flight.departureLabel)} at ${escapeHtml(wizard.flight.departureClock)} · ${wizard.passengerCount} passenger(s)`,
      bodyHtml, buttons, { steps: stepIndicator(wizard.step), note });
  }

  function renderWizard() {
    const wizard = state.wizard;
    if (!wizard) return;
    if (wizard.step === 0) return renderPassengerStep();
    if (wizard.step === 1) return renderSeatStep();
    if (wizard.step === 2) return renderExtrasStep();
    if (wizard.step === 3) return renderReviewStep();
    return renderPaymentStep();
  }

  function renderPassengerStep() {
    const wizard = state.wizard;
    const rows = wizard.passengers.map((passenger, index) => `
      <div class="pax-card" data-pax="${index}">
        <div class="pax-title"><span class="pax-num">${index + 1}</span> Passenger ${index + 1}</div>
        <div class="pax-grid">
          <label>Full name<input data-field="fullName" data-index="${index}" value="${escapeHtml(passenger.fullName)}" placeholder="As per ID" required></label>
          <label>Age<input data-field="age" data-index="${index}" type="number" min="1" max="120" value="${passenger.age}" required></label>
          <label>Gender<select data-field="gender" data-index="${index}">
            ${["MALE", "FEMALE", "OTHER"].map(value => `<option value="${value}" ${passenger.gender === value ? "selected" : ""}>${value[0] + value.slice(1).toLowerCase()}</option>`).join("")}
          </select></label>
        </div>
        <div class="pax-grid">
          <label>Email<input data-field="email" data-index="${index}" type="email" value="${escapeHtml(passenger.email)}" required></label>
          <label>Phone<input data-field="phone" data-index="${index}" value="${escapeHtml(passenger.phone)}" required></label>
          <label>Passport (optional)<input data-field="passportNumber" data-index="${index}" value="${escapeHtml(passenger.passportNumber || "")}"></label>
        </div>
      </div>`).join("");

    wizardShell(`
      <div class="form-section">
        <h3>Contact details</h3>
        <div class="field-row">
          <label>Contact email<input id="contactEmail" type="email" value="${escapeHtml(wizard.contactEmail)}" required></label>
          <label>Contact phone<input id="contactPhone" value="${escapeHtml(wizard.contactPhone)}" required></label>
        </div>
      </div>
      <div class="form-section"><h3>Passengers</h3>${rows}</div>`,
      [
        { label: "Cancel", className: "btn btn-ghost", action: closeModal },
        { label: "Continue to seats →", className: "btn btn-primary", action: continueFromPassengers },
      ], "Seats are held for 15 minutes while you pay.");
    $$("[data-field]").forEach(input => input.addEventListener("input", event => {
      const index = Number(event.target.dataset.index);
      const field = event.target.dataset.field;
      wizard.passengers[index][field] = field === "age" ? Number(event.target.value) : event.target.value;
    }));
    $("#contactEmail").addEventListener("input", event => wizard.contactEmail = event.target.value);
    $("#contactPhone").addEventListener("input", event => wizard.contactPhone = event.target.value);
  }

  function continueFromPassengers() {
    const wizard = state.wizard;
    wizard.contactEmail = $("#contactEmail").value.trim();
    wizard.contactPhone = $("#contactPhone").value.trim();
    if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(wizard.contactEmail)) return toast("Enter a valid contact email.", "error");
    if (!/^\d{10}$/.test(wizard.contactPhone)) return toast("Enter a 10-digit contact phone number.", "error");
    for (const [index, passenger] of wizard.passengers.entries()) {
      if (!passenger.fullName.trim()) return toast(`Enter the full name for passenger ${index + 1}.`, "error");
      if (!(passenger.age >= 1 && passenger.age <= 120)) return toast(`Enter a valid age for passenger ${index + 1}.`, "error");
      if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(passenger.email)) return toast(`Enter a valid email for passenger ${index + 1}.`, "error");
      if (!/^\d{10}$/.test(passenger.phone)) return toast(`Enter a 10-digit phone for passenger ${index + 1}.`, "error");
    }
    wizard.step = 1;
    renderWizard();
  }

  async function renderSeatStep() {
    const wizard = state.wizard;
    wizardShell(`<div class="loading">Loading seat map…</div>`,
      [{ label: "← Back", className: "btn btn-ghost", action: () => { wizard.step = 0; renderWizard(); } },
       { label: "Continue to extras →", className: "btn btn-primary", action: continueFromSeats }],
      "Select exactly one seat per passenger.");
    try {
      const seats = await api(`/flights/${wizard.flight.id}/seats`);
      wizard.seats = seats;
      if (!wizard.seatIds.length) {
        // Default to Economy so the first total reflects the advertised "from" fare.
        const available = seats.filter(seat => seat.available);
        const economy = available.filter(seat => !seat.business);
        const preferred = economy.length >= wizard.passengerCount ? economy : available;
        wizard.seatIds = preferred.slice(0, wizard.passengerCount).map(seat => seat.id);
      }
      drawSeatMap();
    } catch (error) {
      toast(error.message, "error");
    }
  }

  function drawSeatMap() {
    const wizard = state.wizard;
    if (!wizard || wizard.step !== 1) return;
    const seats = wizard.seats || [];
    const business = seats.filter(seat => seat.business);
    const economy = seats.filter(seat => !seat.business);

    const cabin = (title, subtitle, list) => {
      const rows = {};
      list.forEach(seat => { (rows[seat.row] = rows[seat.row] || []).push(seat); });
      return `<div class="seat-cabin">
        <div class="cabin-title"><strong>${title}</strong><span>${subtitle}</span></div>
        <div class="seat-map">${Object.keys(rows).sort((a, b) => Number(a) - Number(b)).map(row => {
          const seatsInRow = rows[row].sort((a, b) => a.column.localeCompare(b.column));
          const left = seatsInRow.filter(seat => ["A", "B", "C"].includes(seat.column));
          const right = seatsInRow.filter(seat => ["D", "E", "F"].includes(seat.column));
          const render = seat => `<button type="button" class="seat ${seat.business ? "business" : ""} ${wizard.seatIds.includes(seat.id) ? "selected" : ""} ${seat.available ? "" : "occupied"}"
             data-seat="${seat.id}" ${seat.available ? "" : "disabled"} title="${seat.seatNumber} · ${money(seat.price)}">${seat.seatNumber}</button>`;
          return `<div class="seat-row"><span class="seat-row-label">${row}</span>${left.map(render).join("")}
            <span class="seat-spacer"></span>${right.map(render).join("")}</div>`;
        }).join("")}</div></div>`;
    };

    const body = `
      <div class="seat-legend">
        <span><i class="legend-dot"></i> Available</span>
        <span><i class="legend-dot selected"></i> Selected</span>
        <span><i class="legend-dot business"></i> Business</span>
        <span><i class="legend-dot occupied"></i> Occupied</span>
        <span class="seat-counter">${wizard.seatIds.length} / ${wizard.passengerCount} selected</span>
      </div>
      ${cabin("Business cabin", "Premium fare · extra legroom", business)}
      ${cabin("Economy cabin", "Standard fare", economy)}`;

    const modalBody = $(".modal-body");
    if (modalBody) {
      modalBody.innerHTML = body;
      $$("[data-seat]", modalBody).forEach(button => button.addEventListener("click", () => toggleSeat(Number(button.dataset.seat))));
    }
  }

  function toggleSeat(seatId) {
    const wizard = state.wizard;
    const index = wizard.seatIds.indexOf(seatId);
    if (index >= 0) {
      wizard.seatIds.splice(index, 1);
    } else {
      if (wizard.seatIds.length >= wizard.passengerCount) {
        toast(`You can select only ${wizard.passengerCount} seat(s).`, "error");
        return;
      }
      wizard.seatIds.push(seatId);
    }
    drawSeatMap();
  }

  function continueFromSeats() {
    const wizard = state.wizard;
    if (wizard.seatIds.length !== wizard.passengerCount) {
      return toast(`Select exactly ${wizard.passengerCount} seat(s).`, "error");
    }
    wizard.step = 2;
    renderWizard();
  }

  function renderExtrasStep() {
    const wizard = state.wizard;
    const cards = state.addons.filter(addOn => addOn.active).map(addOn => `
      <label class="addon-card">
        <input type="checkbox" data-addon="${addOn.id}" ${wizard.addOnIds.includes(addOn.id) ? "checked" : ""}>
        <span class="addon-icon">＋</span>
        <span><span class="addon-name">${escapeHtml(addOn.name)}</span>
        <span class="addon-desc">${escapeHtml(addOn.description)}</span></span>
        <span class="addon-price">${money(addOn.price)}${addOn.perPassenger ? " / traveller" : ""}</span>
      </label>`).join("");

    wizardShell(`
      <div class="form-section"><h3>Optional extras</h3>
      <div class="addon-list">${cards || '<p class="muted">No extras are currently available.</p>'}</div></div>
      ${farePreview()}`,
      [{ label: "← Back", className: "btn btn-ghost", action: () => { wizard.step = 1; renderWizard(); } },
       { label: "Review booking →", className: "btn btn-primary", action: () => { wizard.step = 3; renderWizard(); } }],
      "Extras are added to the final total automatically.");
    $$("[data-addon]").forEach(input => input.addEventListener("change", () => {
      const id = Number(input.dataset.addon);
      if (input.checked) {
        if (!wizard.addOnIds.includes(id)) wizard.addOnIds.push(id);
      } else {
        wizard.addOnIds = wizard.addOnIds.filter(value => value !== id);
      }
      const box = $(".modal-body .fare-box");
      if (box) box.outerHTML = farePreview(true);
    }));
  }

  function farePreview(asHtml = false) {
    const wizard = state.wizard;
    const flight = wizard.flight;
    const seats = (wizard.seats || []).filter(seat => wizard.seatIds.includes(seat.id));
    const base = seats.reduce((sum, seat) => sum + Number(seat.price), 0);
    const airportFees = 250 * wizard.passengerCount;
    const taxes = Math.round((base * 0.12 + airportFees) * 100) / 100;
    const addOnTotal = state.addons.filter(addOn => wizard.addOnIds.includes(addOn.id))
      .reduce((sum, addOn) => sum + Number(addOn.price) * (addOn.perPassenger ? wizard.passengerCount : 1), 0);
    const total = Math.round((base + taxes + addOnTotal) * 100) / 100;
    const html = `<div class="fare-box">
      <div class="fare-row"><span>Base fare (${seats.length} seat${seats.length === 1 ? "" : "s"})</span><strong>${money(base)}</strong></div>
      <div class="fare-row"><span>Taxes (12%) + airport fee (₹250 × ${wizard.passengerCount})</span><strong>${money(taxes)}</strong></div>
      <div class="fare-row"><span>Extras</span><strong>${money(addOnTotal)}</strong></div>
      <div class="fare-row total"><span>Total payable</span><span>${money(total)}</span></div>
    </div>`;
    return asHtml ? html : html;
  }

  function renderReviewStep() {
    const wizard = state.wizard;
    const seats = (wizard.seats || []).filter(seat => wizard.seatIds.includes(seat.id));
    const seatById = new Map((wizard.seats || []).map(seat => [seat.id, seat]));
    const passengerRows = wizard.passengers.map((passenger, index) => {
      const seat = seatById.get(wizard.seatIds[index]);
      return `<tr><td>${index + 1}</td><td>${escapeHtml(passenger.fullName)}</td><td>${passenger.age}</td>
      <td>${escapeHtml(passenger.gender[0] + passenger.gender.slice(1).toLowerCase())}</td>
      <td>${seat ? escapeHtml(seat.seatNumber) : "—"}</td>
      <td>${seat ? escapeHtml(seat.classLabel) : "—"}</td></tr>`;
    }).join("");
    const extras = state.addons.filter(addOn => wizard.addOnIds.includes(addOn.id))
      .map(addOn => escapeHtml(addOn.name)).join(", ") || "None";

    wizardShell(`
      <div class="detail-grid">
        <div class="detail-panel">
          <h3>Itinerary</h3>
          <div class="kv"><span>Flight</span><span>${escapeHtml(wizard.flight.flightNumber)}</span></div>
          <div class="kv"><span>Route</span><span>${escapeHtml(wizard.flight.route)}</span></div>
          <div class="kv"><span>Departure</span><span>${escapeHtml(wizard.flight.departureLabel)}, ${escapeHtml(wizard.flight.departureClock)}</span></div>
          <div class="kv"><span>Contact</span><span>${escapeHtml(wizard.contactEmail)}</span></div>
        </div>
        <div class="detail-panel">
          <h3>Extras</h3>
          <p class="muted">${extras}</p>
          <div class="kv"><span>Seats</span><span>${seats.map(seat => escapeHtml(seat.seatNumber)).join(", ")}</span></div>
          <div class="kv"><span>Passengers</span><span>${wizard.passengerCount}</span></div>
        </div>
        <div class="detail-panel detail-full">
          <h3>Passengers</h3>
          <table class="mini-table"><thead><tr><th>#</th><th>Name</th><th>Age</th><th>Gender</th><th>Seat</th><th>Cabin</th></tr></thead>
          <tbody>${passengerRows}</tbody></table>
        </div>
      </div>
      ${farePreview()}`,
      [{ label: "← Back", className: "btn btn-ghost", action: () => { wizard.step = 2; renderWizard(); } },
       { label: "Proceed to payment →", className: "btn btn-primary", action: () => { wizard.step = 4; renderWizard(); } }],
      "Review the details before continuing.");
  }

  function renderPaymentStep() {
    const wizard = state.wizard;
    const seats = (wizard.seats || []).filter(seat => wizard.seatIds.includes(seat.id));
    const base = seats.reduce((sum, seat) => sum + Number(seat.price), 0);
    const airportFees = 250 * wizard.passengerCount;
    const taxes = Math.round((base * 0.12 + airportFees) * 100) / 100;
    const addOnTotal = state.addons.filter(addOn => wizard.addOnIds.includes(addOn.id))
      .reduce((sum, addOn) => sum + Number(addOn.price) * (addOn.perPassenger ? wizard.passengerCount : 1), 0);
    const total = Math.round((base + taxes + addOnTotal) * 100) / 100;

    const declined = wizard.declined ? `<div class="form-error visible" style="margin-bottom:12px">${escapeHtml(wizard.declined)}</div>` : "";

    wizardShell(`
      ${declined}
      <div class="payment-layout">
        <div class="payment-box">
          <div class="method-tabs" id="methodTabs">
            <button type="button" class="method-tab active" data-method="CREDIT_CARD">Credit Card</button>
            <button type="button" class="method-tab" data-method="DEBIT_CARD">Debit Card</button>
            <button type="button" class="method-tab" data-method="NET_BANKING">Net Banking</button>
            <button type="button" class="method-tab" data-method="UPI">UPI</button>
          </div>
          <div class="payment-fields" id="cardFields">
            <label>Card number<input id="cardNumber" placeholder="4111 1111 1111 1111" value="4111 1111 1111 1111"></label>
            <label>Card holder<input id="cardHolder" placeholder="Name on card" value="${escapeHtml(wizard.passengers[0].fullName)}"></label>
            <div class="field-row">
              <label>Expiry<input id="expiry" placeholder="MM/YY" value="12/30"></label>
              <label>CVV<input id="cvv" placeholder="123" value="123" maxlength="4"></label>
            </div>
            <div class="demo-note">Simulation: card ending <strong>0002</strong> is declined. Use 4111 1111 1111 1111 to approve.</div>
          </div>
          <div class="payment-fields hidden" id="netBankingFields">
            <label>Bank<select id="bankName"><option>Aero Bank</option><option>Metro Bank</option><option>National Trust</option></select></label>
            <label>Net-banking user ID<input id="netBankingUserId" placeholder="your-user-id"></label>
            <div class="demo-note">Simulation: user <strong>failuser</strong> is declined.</div>
          </div>
          <div class="payment-fields hidden" id="upiFields">
            <label>UPI ID<input id="upiId" placeholder="name@bank" value="demo@upi"></label>
            <div class="demo-note">Simulation: <strong>fail@upi</strong> is declined.</div>
          </div>
        </div>
        <div>
          <div class="payment-amount">
            <span class="eyebrow" style="color:#bfe0ff">AMOUNT PAYABLE</span>
            <div class="amount">${money(total)}</div>
            <p>${escapeHtml(wizard.flight.flightNumber)} · ${wizard.passengerCount} passenger(s) · seats ${seats.map(seat => escapeHtml(seat.seatNumber)).join(", ")}</p>
          </div>
          ${farePreview()}
        </div>
      </div>`,
      [
        ...(wizard.pendingBookingId ? [] : [{ label: "← Back", className: "btn btn-ghost", action: () => { wizard.step = 3; renderWizard(); } }]),
        { label: wizard.pendingBookingId ? "Retry payment" : "Pay " + money(total), className: "btn btn-primary", action: submitPayment },
      ],
      wizard.pendingBookingId
        ? "Your seats are held. Retry payment before the 15-minute window closes."
        : "Payment is simulated; no real money is charged.");

    $$("[data-method]").forEach(button => button.addEventListener("click", () => {
      $$("[data-method]").forEach(item => item.classList.toggle("active", item === button));
      $("#cardFields").classList.toggle("hidden", !["CREDIT_CARD", "DEBIT_CARD"].includes(button.dataset.method));
      $("#netBankingFields").classList.toggle("hidden", button.dataset.method !== "NET_BANKING");
      $("#upiFields").classList.toggle("hidden", button.dataset.method !== "UPI");
    }));
  }

  function paymentPayload() {
    const method = $(".method-tab.active").dataset.method;
    if (method === "CREDIT_CARD" || method === "DEBIT_CARD") {
      return { method, cardNumber: $("#cardNumber").value, cardHolder: $("#cardHolder").value, expiry: $("#expiry").value, cvv: $("#cvv").value };
    }
    if (method === "NET_BANKING") {
      return { method, bankName: $("#bankName").value, netBankingUserId: $("#netBankingUserId").value };
    }
    return { method, upiId: $("#upiId").value };
  }

  async function submitPayment() {
    const wizard = state.wizard;
    const buttons = $$("#modalButtons button");
    buttons.forEach(button => button.disabled = true);
    const note = $("#modalNote");
    if (note) note.textContent = "Processing simulated payment…";
    try {
      let booking;
      if (wizard.pendingBookingId) {
        booking = await api(`/bookings/${wizard.pendingBookingId}/pay`, { method: "POST", body: { payment: paymentPayload() } });
      } else {
        booking = await api("/bookings", {
          method: "POST",
          body: {
            flightId: wizard.flight.id,
            passengers: wizard.passengers,
            contactEmail: wizard.contactEmail,
            contactPhone: wizard.contactPhone,
            seatIds: wizard.seatIds,
            addOnIds: wizard.addOnIds,
            payment: paymentPayload(),
          },
        });
      }
      state.wizard = null;
      showConfirmation(booking);
      toast("Payment approved. Your booking is confirmed.", "success");
    } catch (error) {
      if (error.status === 402 && error.payload && error.payload.bookingId) {
        wizard.pendingBookingId = error.payload.bookingId;
        wizard.declined = error.payload.error;
        renderWizard();
        toast("Payment declined. You can retry.", "error");
        return;
      }
      toast(error.message, "error");
      buttons.forEach(button => button.disabled = false);
      if (note) note.textContent = "";
    }
  }

  function showConfirmation(booking) {
    openModal("Booking confirmed", "Your seats are reserved and your PNR has been issued.", `
      <div class="confirm-box">
        <div class="confirm-icon">✓</div>
        <h2>${escapeHtml(booking.route)}</h2>
        <p class="muted">${escapeHtml(booking.departureLabel)} · ${escapeHtml(booking.flightNumber)}</p>
        <div class="confirm-pnr">
          <div class="label">PNR</div>
          <div class="pnr">${escapeHtml(booking.pnr)}</div>
        </div>
        <div class="confirm-facts">
          <div><div class="label">Passengers</div><div class="value">${booking.passengerCount}</div></div>
          <div><div class="label">Seats</div><div class="value">${escapeHtml(booking.seatNumbers)}</div></div>
          <div><div class="label">Amount paid</div><div class="value">${money(booking.totalAmount)}</div></div>
        </div>
        <p class="muted">A confirmation has been written to the simulated outbox. Download your e-ticket below.</p>
      </div>`,
      [{ label: "Download e-ticket", className: "btn btn-secondary", action: () => window.open(`/api/bookings/${booking.id}/ticket`, "_blank") },
       { label: "My bookings", className: "btn btn-primary", action: () => { closeModal(); navigate("bookings"); } }]);
  }

  // ------------------------------------------------------------------ bookings

  const statusClass = (status) => {
    switch (status) {
      case "CONFIRMED": return "status-confirmed";
      case "PENDING_PAYMENT": return "status-pending";
      default: return "status-cancelled";
    }
  };

  async function loadBookings() {
    const container = $("#bookingList");
    container.innerHTML = `<div class="loading">Loading bookings…</div>`;
    try {
      const bookings = await api("/bookings");
      if (!bookings.length) {
        container.innerHTML = `<div class="empty-state"><strong>No bookings yet</strong>Search flights to make your first reservation.</div>`;
        return;
      }
      container.innerHTML = bookings.map(booking => `
        <article class="booking-card">
          <div class="booking-top">
            <div>
              <div class="booking-pnr">${escapeHtml(booking.pnrDisplay)}</div>
              <div class="booking-route">${escapeHtml(booking.route)}</div>
              <div class="booking-sub">${escapeHtml(booking.flightNumber)} · ${escapeHtml(booking.departureLabel)}, ${escapeHtml(booking.departureClock)}</div>
            </div>
            <span class="status-pill ${statusClass(booking.status)}">${escapeHtml(booking.statusLabel)}</span>
          </div>
          <div class="booking-facts">
            <div><div class="fact-label">Passengers</div><div class="fact-value">${booking.passengerCount}</div></div>
            <div><div class="fact-label">Seats</div><div class="fact-value">${escapeHtml(booking.seatNumbers)}</div></div>
            <div><div class="fact-label">Total</div><div class="fact-value">${money(booking.totalAmount)}</div></div>
          </div>
          <div class="booking-actions">
            <button class="btn btn-ghost btn-small" data-view="${booking.id}" type="button">View details</button>
            ${booking.confirmed ? `<button class="btn btn-secondary btn-small" data-ticket="${booking.id}" type="button">E-ticket</button>` : ""}
            ${booking.pending ? `<button class="btn btn-primary btn-small" data-pay="${booking.id}" type="button">Pay now</button>` : ""}
            ${booking.canCancel ? `<button class="btn btn-danger btn-small" data-cancel="${booking.id}" type="button">Cancel</button>` : ""}
          </div>
        </article>`).join("");
      $$("[data-view]", container).forEach(button => button.addEventListener("click", () => showBooking(Number(button.dataset.view), bookings)));
      $$("[data-ticket]", container).forEach(button => button.addEventListener("click", () => window.open(`/api/bookings/${button.dataset.ticket}/ticket`, "_blank")));
      $$("[data-pay]", container).forEach(button => button.addEventListener("click", () => payExisting(Number(button.dataset.pay))));
      $$("[data-cancel]", container).forEach(button => button.addEventListener("click", () => cancelBooking(Number(button.dataset.cancel))));
    } catch (error) {
      container.innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  function showBooking(id, bookings) {
    const booking = bookings.find(item => item.id === id);
    if (!booking) return;
    const passengers = booking.passengers.map(passenger => `
      <tr><td>${escapeHtml(passenger.name)}</td><td>${passenger.age}</td>
      <td>${escapeHtml(passenger.genderLabel)}</td><td>${escapeHtml(passenger.seatNumber || "—")}</td>
      <td>${passenger.seatClass ? escapeHtml(passenger.seatClass) : "—"}</td>
      <td>${money(passenger.ticketPrice)}</td></tr>`).join("");
    const extras = booking.addOns.length
      ? booking.addOns.map(addOn => `${escapeHtml(addOn.name)} × ${addOn.quantity} — ${money(addOn.amount)}`).join("<br>")
      : "None";
    const payment = booking.payment
      ? `<div class="kv"><span>Method</span><span>${escapeHtml(booking.payment.methodLabel)}</span></div>
         <div class="kv"><span>Reference</span><span>${escapeHtml(booking.payment.transactionRef || "—")}</span></div>
         <div class="kv"><span>Masked detail</span><span>${escapeHtml(booking.payment.maskedDetail || "—")}</span></div>`
      : `<p class="muted">Payment is pending.</p>`;
    const cancellation = booking.cancellation
      ? `<div class="detail-panel detail-full"><h3>Cancellation</h3>
         <div class="kv"><span>Refund</span><span>${money(booking.cancellation.refundAmount)}</span></div>
         <div class="kv"><span>Cancellation fee</span><span>${money(booking.cancellation.cancellationFee)}</span></div>
         <div class="kv"><span>Reason</span><span>${escapeHtml(booking.cancellation.reason || "—")}</span></div></div>`
      : "";

    openModal(`Booking ${escapeHtml(booking.pnrDisplay)}`, `${escapeHtml(booking.route)} · ${escapeHtml(booking.departureLabel)}`, `
      <div class="detail-grid">
        <div class="detail-panel">
          <h3>Itinerary</h3>
          <div class="kv"><span>Flight</span><span>${escapeHtml(booking.flightNumber)}</span></div>
          <div class="kv"><span>Departure</span><span>${escapeHtml(booking.departureLabel)}, ${escapeHtml(booking.departureClock)}</span></div>
          <div class="kv"><span>Status</span><span>${escapeHtml(booking.statusLabel)}</span></div>
          <div class="kv"><span>Booked on</span><span>${escapeHtml(booking.createdLabel)}</span></div>
        </div>
        <div class="detail-panel">
          <h3>Payment</h3>
          <div class="kv"><span>Base fare</span><span>${money(booking.baseFare)}</span></div>
          <div class="kv"><span>Taxes &amp; fees</span><span>${money(booking.taxes)}</span></div>
          <div class="kv"><span>Extras</span><span>${money(booking.addOnTotal)}</span></div>
          <div class="kv"><span>Total</span><span>${money(booking.totalAmount)}</span></div>
          ${payment}
        </div>
        <div class="detail-panel detail-full">
          <h3>Passengers</h3>
          <table class="mini-table"><thead><tr><th>Name</th><th>Age</th><th>Gender</th><th>Seat</th><th>Cabin</th><th>Fare</th></tr></thead>
          <tbody>${passengers}</tbody></table>
        </div>
        <div class="detail-panel"><h3>Extras</h3><p class="muted">${extras}</p></div>
        <div class="detail-panel"><h3>Contact</h3>
          <div class="kv"><span>Email</span><span>${escapeHtml(booking.contactEmail)}</span></div>
          <div class="kv"><span>Phone</span><span>${escapeHtml(booking.contactPhone)}</span></div></div>
        ${cancellation}
      </div>`,
      [
        ...(booking.confirmed ? [{ label: "Download e-ticket", className: "btn btn-secondary", action: () => window.open(`/api/bookings/${booking.id}/ticket`, "_blank") }] : []),
        { label: "Close", className: "btn btn-primary", action: closeModal },
      ]);
  }

  async function payExisting(id) {
    try {
      const booking = await api("/bookings/" + id);
      state.wizard = null;
      openModal(`Pay for ${escapeHtml(booking.pnrDisplay)}`, `${escapeHtml(booking.route)} · ${money(booking.totalAmount)}`, `
        <div class="form-error" id="payError"></div>
        <label>Payment method<select id="quickMethod">
          <option value="CREDIT_CARD">Credit Card</option><option value="DEBIT_CARD">Debit Card</option>
          <option value="UPI">UPI</option><option value="NET_BANKING">Net Banking</option>
        </select></label>
        <div id="quickFields" style="margin-top:12px;display:grid;gap:10px">
          <label>Card number<input id="quickCard" value="4111 1111 1111 1111"></label>
          <div class="field-row"><label>Expiry<input id="quickExpiry" value="12/30"></label><label>CVV<input id="quickCvv" value="123"></label></div>
        </div>
        <div class="demo-note">Card ending 0002, UPI fail@upi and net-banking user failuser trigger a decline.</div>`,
        [{ label: "Cancel", className: "btn btn-ghost", action: closeModal },
         { label: "Pay now", className: "btn btn-primary", action: () => submitQuickPayment(booking) }]);
      $("#quickMethod").addEventListener("change", event => {
        const method = event.target.value;
        const fields = $("#quickFields");
        if (method === "UPI") {
          fields.innerHTML = `<label>UPI ID<input id="quickUpi" value="demo@upi"></label>`;
        } else if (method === "NET_BANKING") {
          fields.innerHTML = `<label>Bank<select id="quickBank"><option>Aero Bank</option><option>Metro Bank</option></select></label>
            <label>User ID<input id="quickUser" placeholder="user id"></label>`;
        } else {
          fields.innerHTML = `<label>Card number<input id="quickCard" value="4111 1111 1111 1111"></label>
            <div class="field-row"><label>Expiry<input id="quickExpiry" value="12/30"></label><label>CVV<input id="quickCvv" value="123"></label></div>`;
        }
      });
    } catch (error) {
      toast(error.message, "error");
    }
  }

  async function submitQuickPayment(booking) {
    const method = $("#quickMethod").value;
    let payment;
    if (method === "UPI") payment = { method, upiId: $("#quickUpi").value };
    else if (method === "NET_BANKING") payment = { method, bankName: $("#quickBank").value, netBankingUserId: $("#quickUser").value };
    else payment = { method, cardNumber: $("#quickCard").value, cardHolder: state.user.fullName, expiry: $("#quickExpiry").value, cvv: $("#quickCvv").value };
    try {
      await api(`/bookings/${booking.id}/pay`, { method: "POST", body: { payment } });
      closeModal();
      toast("Payment approved. Booking confirmed.", "success");
      loadBookings();
    } catch (error) {
      if (error.status === 402) showError("#payError", error.payload.error);
      else showError("#payError", error.message);
    }
  }

  async function cancelBooking(id) {
    try {
      const booking = await api("/bookings/" + id);
      const confirmed = booking.confirmed;
      openModal("Cancel booking", escapeHtml(booking.pnrDisplay), `
        <p class="muted" style="margin-bottom:12px">${confirmed
          ? "Cancelling a confirmed booking releases the seats and generates a refund according to the policy."
          : "This booking is awaiting payment. Cancelling releases the held seats immediately."}</p>
        ${confirmed ? `<div class="fare-box" style="margin-bottom:12px">
          <div class="fare-row"><span>Amount paid</span><strong>${money(booking.totalAmount)}</strong></div>
          <div class="fare-row"><span>Refund policy</span><strong>≥7 days 90% · ≥48h 75% · ≥2h 50%</strong></div></div>` : ""}
        <label>Reason<select id="cancelReason">
          <option>Change of plans</option><option>Booked by mistake</option>
          <option>Found a better option</option><option>Other</option>
        </select></label>
        <div class="form-error" id="cancelError"></div>`,
        [{ label: "Keep booking", className: "btn btn-ghost", action: closeModal },
         { label: confirmed ? "Confirm cancellation" : "Release seats", className: "btn btn-danger", action: () => performCancel(id) }]);
    } catch (error) {
      toast(error.message, "error");
    }
  }

  async function performCancel(id) {
    try {
      await api(`/bookings/${id}/cancel`, { method: "POST", body: { reason: $("#cancelReason").value } });
      closeModal();
      toast("Booking cancelled and seats released.", "success");
      loadBookings();
    } catch (error) {
      showError("#cancelError", error.message);
    }
  }

  // ------------------------------------------------------------------ admin

  function renderAdmin() {
    $$(".subnav-link").forEach(button => button.classList.toggle("active", button.dataset.adminTab === state.adminTab));
    const content = $("#adminContent");
    content.innerHTML = `<div class="loading">Loading ${state.adminTab}…</div>`;
    if (state.adminTab === "overview") loadAdminOverview();
    else if (state.adminTab === "flights") loadAdminFlights();
    else if (state.adminTab === "bookings") loadAdminBookings();
    else if (state.adminTab === "passengers") loadAdminPassengers();
    else loadAdminCancellations();
  }

  async function loadAdminOverview() {
    const content = $("#adminContent");
    try {
      const [stats, revenue, routes, recent] = await Promise.all([
        api("/admin/stats"), api("/admin/revenue?days=7"), api("/admin/routes"), api("/admin/bookings?status="),
      ]);
      const maxRevenue = Math.max(1, ...revenue.map(point => Number(point.amount)));
      const chart = revenue.map(point => `
        <div class="rev-bar-wrap" title="${escapeHtml(point.label)}: ${money(point.amount)}">
          <span class="rev-value">${money(point.amount)}</span>
          <div class="rev-bar" style="height:${Math.max(4, Number(point.amount) / maxRevenue * 100)}%"></div>
          <span class="rev-label">${escapeHtml(point.label.slice(0, 6))}</span>
        </div>`).join("");
      const routeRows = routes.slice(0, 6).map(route => `<tr><td>${escapeHtml(route.route)}</td>
        <td>${escapeHtml(route.flightNumber)}</td><td class="right">${route.bookings}</td>
        <td class="right">${route.passengers}</td><td class="right">${money(route.revenue)}</td></tr>`).join("");
      const recentRows = recent.slice(0, 6).map(booking => `<tr><td>${escapeHtml(booking.pnrDisplay)}</td>
        <td>${escapeHtml(booking.customerName || booking.contactEmail || "—")}</td>
        <td>${escapeHtml(booking.route)}</td><td><span class="status-pill ${statusClass(booking.status)}">${escapeHtml(booking.statusLabel)}</span></td>
        <td class="right">${money(booking.totalAmount)}</td></tr>`).join("");

      content.innerHTML = `
        <div class="stat-grid">
          ${statCard("Total revenue", money(stats.totalRevenue), "Confirmed bookings", "green")}
          ${statCard("Confirmed bookings", stats.confirmedBookings, `${stats.totalBookings} total bookings`, "blue")}
          ${statCard("Today's revenue", money(stats.todayRevenue), `${stats.todayBookings} booked today`, "")}
          ${statCard("Upcoming flights", stats.upcomingFlights, `${stats.totalFlights} flights in inventory`, "blue")}
          ${statCard("Registered users", stats.totalUsers, "Passengers and admins", "")}
          ${statCard("Refunds", money(stats.totalRefunds), `${stats.cancelledBookings} cancellations`, "red")}
        </div>
        <div class="admin-grid">
          <div class="panel"><div class="panel-head"><h3>Revenue · last 7 days</h3></div>
            <div class="revenue-chart">${chart || '<p class="muted">No revenue recorded yet.</p>'}</div></div>
          <div class="panel"><div class="panel-head"><h3>Top routes by revenue</h3></div>
            <div class="table-wrap"><table class="data-table"><thead><tr><th>Route</th><th>Flight</th><th class="right">Bookings</th><th class="right">Passengers</th><th class="right">Revenue</th></tr></thead>
            <tbody>${routeRows || '<tr><td colspan="5" class="empty-cell">No route revenue yet.</td></tr>'}</tbody></table></div></div>
        </div>
        <div class="panel"><div class="panel-head"><h3>Recent bookings</h3></div>
          <div class="table-wrap"><table class="data-table"><thead><tr><th>PNR</th><th>Customer</th><th>Route</th><th>Status</th><th class="right">Amount</th></tr></thead>
          <tbody>${recentRows || '<tr><td colspan="5" class="empty-cell">No bookings yet.</td></tr>'}</tbody></table></div></div>`;
    } catch (error) {
      content.innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  function statCard(caption, value, note, tone) {
    return `<div class="stat-card"><div class="stat-icon ${tone || ""}">◆</div>
      <div><div class="stat-caption">${escapeHtml(caption)}</div>
      <div class="stat-value">${escapeHtml(String(value))}</div>
      <div class="stat-note">${escapeHtml(note)}</div></div></div>`;
  }

  async function loadAdminFlights() {
    const content = $("#adminContent");
    try {
      const flights = await api("/admin/flights");
      const rows = flights.map(flight => `<tr>
        <td><strong>${escapeHtml(flight.flightNumber)}</strong><div class="flight-meta">${escapeHtml(flight.airline)}</div></td>
        <td>${escapeHtml(flight.route)}<div class="flight-meta">${escapeHtml(flight.routeCodes)}</div></td>
        <td>${escapeHtml(flight.departureLabel)}<div class="flight-meta">${escapeHtml(flight.departureClock)} → ${escapeHtml(flight.arrivalClock)}</div></td>
        <td class="right">${money(flight.basePrice)}</td>
        <td class="right">${flight.availableSeats} / ${flight.totalSeats}</td>
        <td><span class="status-pill ${flight.status === "SCHEDULED" ? "status-confirmed" : "status-pending"}">${escapeHtml(flight.statusLabel)}</span></td>
        <td><div class="row-actions">
          <button class="btn btn-ghost btn-small" data-edit-flight="${flight.id}" type="button">Edit</button>
          <button class="btn btn-danger btn-small" data-delete-flight="${flight.id}" type="button">Delete</button>
        </div></td></tr>`).join("");
      content.innerHTML = `<div class="panel">
        <div class="panel-head"><h3>Flight inventory</h3>
          <button class="btn btn-primary btn-small" id="addFlight" type="button">+ Add flight</button></div>
        <div class="table-wrap"><table class="data-table"><thead><tr>
          <th>Flight</th><th>Route</th><th>Departure</th><th class="right">Fare</th><th class="right">Seats</th><th>Status</th><th>Actions</th>
        </tr></thead><tbody>${rows || '<tr><td colspan="7" class="empty-cell">No flights.</td></tr>'}</tbody></table></div></div>`;
      $("#addFlight").addEventListener("click", () => showFlightEditor(null));
      $$("[data-edit-flight]").forEach(button => button.addEventListener("click", () => {
        const flight = flights.find(item => item.id === Number(button.dataset.editFlight));
        showFlightEditor(flight);
      }));
      $$("[data-delete-flight]").forEach(button => button.addEventListener("click", async () => {
        if (!confirm("Delete this flight? Flights with bookings cannot be deleted.")) return;
        try {
          await api(`/admin/flights/${button.dataset.deleteFlight}`, { method: "DELETE" });
          toast("Flight deleted.", "success");
          loadAdminFlights();
        } catch (error) {
          toast(error.message, "error");
        }
      }));
    } catch (error) {
      content.innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  function showFlightEditor(flight) {
    const editing = Boolean(flight);
    const departure = flight && flight.departureTime ? flight.departureTime.slice(0, 16) : dateInputValue(new Date(Date.now() + 86400000)) + "T09:30";
    const options = state.locations.map(location =>
      `<option value="${location.id}">${escapeHtml(location.city)} (${escapeHtml(location.code)})</option>`).join("");
    openModal(editing ? "Edit flight" : "Add flight", "Inventory, schedule and capacity", `
      <div class="field-row">
        <label>Flight number<input id="flightNumber" value="${escapeHtml(flight ? flight.flightNumber : "AR")}" placeholder="AR101"></label>
        <label>Airline<input id="airline" value="${escapeHtml(flight ? flight.airline : "AeroReserve")}"></label>
      </div>
      <div class="field-row">
        <label>Origin<select id="originId">${options}</select></label>
        <label>Destination<select id="destinationId">${options}</select></label>
      </div>
      <div class="field-row">
        <label>Departure<input id="departureTime" type="datetime-local" value="${departure}"></label>
        <label>Duration (minutes)<input id="durationMinutes" type="number" min="20" value="${flight ? flight.durationMinutes : 120}"></label>
      </div>
      <div class="field-row">
        <label>Base fare<input id="basePrice" type="number" min="0" step="0.01" value="${flight ? flight.basePrice : 4500}"></label>
        <label>Status<select id="flightStatus">
          ${["SCHEDULED", "DELAYED", "CANCELLED", "DEPARTED"].map(value => `<option value="${value}" ${flight && flight.status === value ? "selected" : ""}>${value[0] + value.slice(1).toLowerCase()}</option>`).join("")}
        </select></label>
      </div>
      <div class="field-row">
        <label>Business seats<input id="businessSeats" type="number" min="0" value="${flight ? flight.businessSeats : 24}"></label>
        <label>Economy seats<input id="economySeats" type="number" min="0" value="${flight ? flight.economySeats : 150}"></label>
      </div>
      <div class="form-error" id="flightError"></div>`,
      [{ label: "Cancel", className: "btn btn-ghost", action: closeModal },
       { label: editing ? "Save changes" : "Create flight", className: "btn btn-primary", action: () => saveFlight(editing ? flight.id : null) }],
      "Capacity and fare are protected once a flight has bookings.");
    if (flight) {
      $("#originId").value = String(flight.origin.id);
      $("#destinationId").value = String(flight.destination.id);
    } else if (state.locations.length > 1) {
      $("#destinationId").value = String(state.locations[1].id);
    }
  }

  async function saveFlight(id) {
    const body = {
      flightNumber: $("#flightNumber").value.trim(),
      airline: $("#airline").value.trim(),
      originId: $("#originId").value,
      destinationId: $("#destinationId").value,
      departureTime: $("#departureTime").value,
      durationMinutes: Number($("#durationMinutes").value),
      basePrice: Number($("#basePrice").value),
      businessSeats: Number($("#businessSeats").value),
      economySeats: Number($("#economySeats").value),
      status: $("#flightStatus").value,
    };
    if (id != null) body.id = id;
    try {
      await api("/admin/flights", { method: "POST", body });
      closeModal();
      toast(id == null ? "Flight created." : "Flight updated.", "success");
      loadAdminFlights();
    } catch (error) {
      showError("#flightError", error.message);
    }
  }

  async function loadAdminBookings() {
    const content = $("#adminContent");
    try {
      const bookings = await api("/admin/bookings?status=");
      const rows = bookings.map(booking => `<tr>
        <td><strong>${escapeHtml(booking.pnrDisplay)}</strong><div class="flight-meta">${escapeHtml(booking.createdLabel)}</div></td>
        <td>${escapeHtml(booking.customerName || "—")}<div class="flight-meta">${escapeHtml(booking.contactEmail || "")}</div></td>
        <td>${escapeHtml(booking.route)}<div class="flight-meta">${escapeHtml(booking.flightNumber)} · ${escapeHtml(booking.departureLabel)}</div></td>
        <td>${booking.passengerCount}</td>
        <td><span class="status-pill ${statusClass(booking.status)}">${escapeHtml(booking.statusLabel)}</span></td>
        <td class="right">${money(booking.totalAmount)}</td>
        <td>${booking.canCancel ? `<button class="btn btn-danger btn-small" data-admin-cancel="${booking.id}" type="button">Cancel</button>` : "—"}</td>
      </tr>`).join("");
      content.innerHTML = `<div class="panel">
        <div class="panel-head"><h3>Booking register</h3><span class="inline-note">${bookings.length} booking(s)</span></div>
        <div class="table-wrap"><table class="data-table"><thead><tr>
          <th>PNR</th><th>Customer</th><th>Flight</th><th>Pax</th><th>Status</th><th class="right">Amount</th><th>Action</th>
        </tr></thead><tbody>${rows || '<tr><td colspan="7" class="empty-cell">No bookings yet.</td></tr>'}</tbody></table></div></div>`;
      $$("[data-admin-cancel]").forEach(button => button.addEventListener("click", async () => {
        if (!confirm("Cancel this booking and issue the applicable refund?")) return;
        try {
          await api(`/admin/bookings/${button.dataset.adminCancel}/cancel`, { method: "POST", body: { reason: "Cancelled by administrator" } });
          toast("Booking cancelled.", "success");
          loadAdminBookings();
        } catch (error) {
          toast(error.message, "error");
        }
      }));
    } catch (error) {
      content.innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  async function loadAdminPassengers() {
    const content = $("#adminContent");
    try {
      const records = await api("/admin/passengers");
      const rows = records.map(record => `<tr>
        <td><strong>${escapeHtml(record.name)}</strong><div class="flight-meta">${escapeHtml(record.email)}</div></td>
        <td>${record.age} · ${escapeHtml(record.gender)}</td>
        <td>${escapeHtml(record.pnr || "—")}</td>
        <td>${escapeHtml(record.flightNumber)}<div class="flight-meta">${escapeHtml(record.route)}</div></td>
        <td>${escapeHtml(record.seatNumber || "—")}</td>
        <td class="right">${money(record.ticketPrice)}</td>
        <td><span class="status-pill ${statusClass(record.status)}">${escapeHtml(record.statusLabel)}</span></td>
      </tr>`).join("");
      content.innerHTML = `<div class="panel">
        <div class="panel-head"><h3>Passenger register</h3><span class="inline-note">${records.length} passenger(s)</span></div>
        <div class="table-wrap"><table class="data-table"><thead><tr>
          <th>Passenger</th><th>Age / Gender</th><th>PNR</th><th>Flight</th><th>Seat</th><th class="right">Fare</th><th>Status</th>
        </tr></thead><tbody>${rows || '<tr><td colspan="7" class="empty-cell">No passenger records yet.</td></tr>'}</tbody></table></div></div>`;
    } catch (error) {
      content.innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  async function loadAdminCancellations() {
    const content = $("#adminContent");
    try {
      const records = await api("/admin/cancellations");
      const rows = records.map(record => `<tr>
        <td><strong>${escapeHtml(record.pnr || "—")}</strong><div class="flight-meta">${escapeHtml(record.customerName || "")}</div></td>
        <td>${escapeHtml(record.route)}<div class="flight-meta">${escapeHtml(record.flightNumber)}</div></td>
        <td class="right">${money(record.refundAmount)}</td>
        <td class="right">${money(record.cancellationFee)}</td>
        <td>${escapeHtml(record.reason || "—")}</td>
        <td>${escapeHtml((record.processedAt || "").replace("T", " ").slice(0, 16))}</td>
      </tr>`).join("");
      content.innerHTML = `<div class="panel">
        <div class="panel-head"><h3>Cancellations &amp; refunds</h3><span class="inline-note">${records.length} record(s)</span></div>
        <div class="table-wrap"><table class="data-table"><thead><tr>
          <th>PNR / Customer</th><th>Flight</th><th class="right">Refund</th><th class="right">Fee</th><th>Reason</th><th>Processed</th>
        </tr></thead><tbody>${rows || '<tr><td colspan="6" class="empty-cell">No cancellations recorded.</td></tr>'}</tbody></table></div></div>`;
    } catch (error) {
      content.innerHTML = `<div class="empty-state">${escapeHtml(error.message)}</div>`;
    }
  }

  // ------------------------------------------------------------------ wiring

  function wire() {
    $$(".auth-tab").forEach(button => button.addEventListener("click", () => switchAuthTab(button.dataset.authTab)));
    $("#loginForm").addEventListener("submit", async event => {
      event.preventDefault();
      clearError("#loginError");
      const button = $("#loginButton");
      button.disabled = true;
      try {
        await signIn($("#loginEmail").value.trim(), $("#loginPassword").value);
      } catch (error) {
        showError("#loginError", error.message);
      } finally {
        button.disabled = false;
      }
    });
    $$("[data-demo]").forEach(button => button.addEventListener("click", () => {
      const admin = button.dataset.demo === "admin";
      $("#loginEmail").value = admin ? "admin@aeroreserve.com" : "demo@aeroreserve.com";
      $("#loginPassword").value = admin ? "Admin@123" : "User@123";
    }));
    $("#registerForm").addEventListener("submit", async event => {
      event.preventDefault();
      clearError("#registerError");
      const button = $("#registerButton");
      button.disabled = true;
      try {
        const user = (await api("/register", {
          method: "POST",
          body: {
            fullName: $("#registerName").value.trim(),
            email: $("#registerEmail").value.trim(),
            phone: $("#registerPhone").value.trim(),
            password: $("#registerPassword").value,
            confirmation: $("#registerConfirmation").value,
          },
        })).user;
        await startSession(user);
        toast("Account created. Welcome aboard!", "success");
      } catch (error) {
        showError("#registerError", error.message);
      } finally {
        button.disabled = false;
      }
    });
    $("#logoutButton").addEventListener("click", async () => {
      try { await api("/logout", { method: "POST" }); } catch (error) { /* ignore */ }
      state.user = null;
      $("#appView").classList.add("hidden");
      $("#loginView").classList.remove("hidden");
      $("#loginPassword").value = "";
    });
    $$(".nav-link").forEach(button => button.addEventListener("click", () => {
      if (button.dataset.nav === "admin" && !state.user.admin) return;
      navigate(button.dataset.nav);
    }));
    $("#searchForm").addEventListener("submit", runSearch);
    $("#swapButton").addEventListener("click", () => {
      const origin = $("#originSelect").value;
      $("#originSelect").value = $("#destinationSelect").value;
      $("#destinationSelect").value = origin;
    });
    $("#upcomingButton").addEventListener("click", loadUpcoming);
    $("#refreshBookings").addEventListener("click", loadBookings);
    $("#refreshAdmin").addEventListener("click", renderAdmin);
    $$(".subnav-link").forEach(button => button.addEventListener("click", () => {
      state.adminTab = button.dataset.adminTab;
      renderAdmin();
    }));
  }

  async function boot() {
    wire();
    const restored = await restoreSession();
    if (!restored) {
      $("#loginView").classList.remove("hidden");
      $("#appView").classList.add("hidden");
    }
  }

  boot();
})();
