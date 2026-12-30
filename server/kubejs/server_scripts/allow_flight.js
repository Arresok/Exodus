// Disables vanilla flight kick for players and Create: Aeronautics / Sable vehicles
ServerEvents.loaded((event) => {
    try {
        event.server.setFlightAllowed(true);
        console.info('[Exodus] Flight kick disabled (allowFlight = true)');
    } catch (e) {
        console.error('[Exodus] Failed to enable allowFlight: ' + e);
    }
});
