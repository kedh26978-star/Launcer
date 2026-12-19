package dev.modloader.launcher;

public final class GameClassLoader extends ClassLoader {
    private final ClassLoader game;

    public GameClassLoader(ClassLoader parent, ClassLoader game) {
        super(parent);
        this.game = game;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        return game.loadClass(name);
    }
}
