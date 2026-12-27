package com.radicall.app.ui.view;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.util.AttributeSet;
import android.view.TextureView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.webrtc.EglBase;
import org.webrtc.EglRenderer;
import org.webrtc.GlRectDrawer;
import org.webrtc.ThreadUtils;
import org.webrtc.VideoFrame;
import org.webrtc.VideoSink;

import java.util.concurrent.CountDownLatch;

/**
 * {@link TextureView}-backed WebRTC {@link VideoSink} so local PiP video is clipped cleanly by
 * parent rounded {@code MaterialCardView} corners and strokes on all Android versions.
 */
public class VideoTextureViewRenderer extends TextureView
        implements VideoSink, TextureView.SurfaceTextureListener {

    private final EglRenderer eglRenderer;
    private boolean initialized;

    public VideoTextureViewRenderer(@NonNull Context context) {
        this(context, null);
    }

    public VideoTextureViewRenderer(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public VideoTextureViewRenderer(
            @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr
    ) {
        super(context, attrs, defStyleAttr);
        this.eglRenderer = new EglRenderer("VideoTextureViewRenderer");
        setSurfaceTextureListener(this);
    }

    /** Initializes the underlying {@link EglRenderer} with the shared WebRTC EGL context. */
    public void init(@NonNull EglBase.Context sharedContext) {
        ThreadUtils.checkIsOnMainThread();
        if (initialized) return;
        eglRenderer.init(sharedContext, EglBase.CONFIG_PLAIN, new GlRectDrawer());
        initialized = true;
        if (isAvailable() && getSurfaceTexture() != null) {
            eglRenderer.createEglSurface(getSurfaceTexture());
            updateLayoutAspectRatio(getWidth(), getHeight());
        }
    }

    /** Mirrors rendered frames horizontally when {@code mirror} is {@code true}. */
    public void setMirror(boolean mirror) {
        eglRenderer.setMirror(mirror);
    }

    /** Releases the underlying {@link EglRenderer} resources. */
    public void release() {
        eglRenderer.release();
        initialized = false;
    }

    @Override
    public void onFrame(@NonNull VideoFrame frame) {
        eglRenderer.onFrame(frame);
    }

    @Override
    public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surface, int width, int height) {
        ThreadUtils.checkIsOnMainThread();
        if (initialized) {
            eglRenderer.createEglSurface(surface);
        }
        updateLayoutAspectRatio(width, height);
    }

    @Override
    public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {
        ThreadUtils.checkIsOnMainThread();
        updateLayoutAspectRatio(width, height);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
        ThreadUtils.checkIsOnMainThread();
        var latch = new CountDownLatch(1);
        eglRenderer.releaseEglSurface(latch::countDown);
        ThreadUtils.awaitUninterruptibly(latch);
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {
    }

    private void updateLayoutAspectRatio(int width, int height) {
        if (width > 0 && height > 0) {
            eglRenderer.setLayoutAspectRatio(width / (float) height);
        }
    }
}
