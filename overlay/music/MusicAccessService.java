package me.aap.fermata.levo.music;
/** Opt-in system notification access is required by Android to enumerate active media sessions.
 * Intentionally does not read, store, log or forward notification contents. */
public final class MusicAccessService extends android.service.notification.NotificationListenerService {}
