//! XOYO's own touch controls, over the game's window.
//!
//! The launcher draws its control layout (LayerController) in a window of its own above the game
//! and sends what the player presses here, through JNI (`android_lib.rs`): the binding tokens that
//! layout already uses ("key.keyboard.w", "key.mouse.left"), camera drags, and the two switches.
//! The game loop takes them up once a frame as if Starling's own touch controls had sent them, so
//! nothing in the game has a second input path. This is not `control.rs`: that socket belongs to
//! the AI agent and refuses everything under No AI.
use std::sync::Mutex;
use std::sync::atomic::{AtomicBool, Ordering};

/// What the launcher's control window did.
pub enum Event {
    /// A binding held (`down`) or released, as the launcher's layout names it.
    Token(String, bool),
    /// A camera drag, in screen pixels.
    Look(f32, f32),
    /// The FPS overlay on, or off.
    Fps(bool),
}

static QUEUE: Mutex<Vec<Event>> = Mutex::new(Vec::new());

/// The launcher's window is over the game and draws the controls: Starling's own touch controls
/// stay out of the way until the player turns the launcher's window off.
static OVERLAY: AtomicBool = AtomicBool::new(false);

/// Adds an event for the game loop. Dropped once the queue is long: a game that stopped drawing
/// must not grow it without bound.
pub fn push(event: Event) {
    let Ok(mut queue) = QUEUE.lock() else {
        return;
    };
    if queue.len() < 256 {
        queue.push(event);
    }
}

/// Takes every event waiting, for the frame about to be drawn.
pub fn take() -> Vec<Event> {
    QUEUE
        .lock()
        .map(|mut queue| std::mem::take(&mut *queue))
        .unwrap_or_default()
}

/// Whether the launcher's control window is up.
pub fn overlay() -> bool {
    OVERLAY.load(Ordering::Relaxed)
}

pub fn set_overlay(on: bool) {
    OVERLAY.store(on, Ordering::Relaxed);
}
