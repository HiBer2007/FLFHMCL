package com.hibernet.flfmod.api.event;

/// 下载相关事件（桥接 `FetchTask.SpeedEvent`）。
public interface DownloadEvents {

    /// 下载速度采样（高频；监听器不要做耗时操作）。
    FLFEvent<Speed> SPEED = FLFEvents.create(Speed.class);

    interface Speed {
        /// @param bytesPerSecond 字节/秒
        void onSpeed(long bytesPerSecond);
    }
}
