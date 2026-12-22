package io.github.capsopasme.snowyhitch.game;

/** 持久化的最小接口 */
public interface Store {
    int get(String key, int def);

    void put(String key, int value);
}
