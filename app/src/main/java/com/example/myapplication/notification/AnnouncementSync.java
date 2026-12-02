package com.example.myapplication.notification;

import android.content.Context;
import android.util.Log;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

/** Subscribes while a screen that uses the inbox is visible. */
public final class AnnouncementSync {
    private final NotificationStore store;
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final Runnable onAccountChanged;
    private final FirebaseAuth.AuthStateListener authListener = ignored -> subscribe();
    private ListenerRegistration registration;
    private int generation;
    private boolean started;

    public AnnouncementSync(Context context, Runnable onAccountChanged) {
        store = NotificationStore.get(context);
        this.onAccountChanged = onAccountChanged;
    }

    public void start() {
        started = true;
        auth.addAuthStateListener(authListener);
    }

    public void stop() {
        started = false;
        auth.removeAuthStateListener(authListener);
        unsubscribe();
    }

    private void unsubscribe() {
        generation++;
        if (registration != null) registration.remove();
        registration = null;
    }

    private void subscribe() {
        if (!started) return;
        unsubscribe();
        String owner = NotificationStore.currentOwner();
        store.claimLocal(owner);
        onAccountChanged.run();
        if (owner.isEmpty()) return;
        int subscription = generation;
        registration = FirebaseFirestore.getInstance().collection("announcements")
                .orderBy("publishedAt", Query.Direction.DESCENDING).limit(100)
                .addSnapshotListener((snapshot, error) -> {
                    if (subscription != generation || !owner.equals(NotificationStore.currentOwner())) return;
                    if (error != null) {
                        Log.w("AnnouncementSync", "无法读取管理员公告", error);
                        return;
                    }
                    if (snapshot == null) return;
                    List<NotificationStore.Message> messages = new ArrayList<>();
                    for (QueryDocumentSnapshot document : snapshot) {
                        Object title = document.get("title");
                        Object body = document.get("body");
                        Object publishedAt = document.get("publishedAt");
                        if (!(title instanceof String) || !(body instanceof String)
                                || !(publishedAt instanceof Timestamp)) continue;
                        String cleanTitle = ((String) title).trim();
                        String cleanBody = ((String) body).trim();
                        if (cleanTitle.isEmpty() || cleanBody.isEmpty()) continue;
                        messages.add(new NotificationStore.Message("announcement:" + document.getId(),
                                NotificationStore.ANNOUNCEMENT, cleanTitle, cleanBody,
                                ((Timestamp) publishedAt).toDate().getTime(), false));
                    }
                    store.addMessages(owner, messages);
                });
    }
}
