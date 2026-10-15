package dev.elifian.chaoslib.common.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * API status annotations read by the chaos-preprocess build plugin. A library build turns {@link Formerly} and
 * {@link Removed} into real bytecode, so mods compiled against an older release keep linking instead of failing
 * with NoSuchMethodError. A mod build derives the lowest library release it needs from {@link Since}, fails when its
 * fabric.mod.json or mods.toml dependency allows an older one, and warns about {@link Experimental} use.
 *
 * The plugin matches these annotations by their nested names (ChaosApi$Since and so on), so another library may ship
 * its own copy of this class in its own package.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosApi {

    private ChaosApi() {
    }

    /**
     * First library release that has this element. On a type it covers its nested types and every member without
     * its own Since. Mods using the element must depend on at least this release.
     */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.FIELD})
    public @interface Since {
        String value();
    }

    /** May change or disappear in any release without bridges. Mods using it get a build warning. */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR, ElementType.FIELD})
    public @interface Experimental {
    }

    /**
     * An earlier binary signature of this method. The build adds a bridge with that name and descriptor which
     * forwards to this method, casting arguments and dropping or casting the result. Old parameter types must be
     * castable to the new ones, the new return type to the old one (or the old one is void).
     */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target(ElementType.METHOD)
    @Repeatable(Formerly.List.class)
    public @interface Formerly {
        /** Old method name; empty keeps the current one. */
        String name() default "";

        /** Old JVM descriptor such as (Ljava/lang/String;I)V; empty keeps the current one. */
        String descriptor() default "";

        @Documented
        @Retention(RetentionPolicy.CLASS)
        @Target(ElementType.METHOD)
        @interface List {
            Formerly[] value();
        }
    }

    /**
     * A method this type no longer has. The build adds it back as a stub, so old mods keep linking: it returns
     * 0, false or null, or throws {@link UnsupportedOperationException} naming the replacement when {@link #fail()}
     * is set.
     */
    @Documented
    @Retention(RetentionPolicy.CLASS)
    @Target(ElementType.TYPE)
    @Repeatable(Removed.List.class)
    public @interface Removed {
        String name();

        /** JVM descriptor of the removed method. */
        String descriptor();

        /** Release that removed it. */
        String since();

        boolean isStatic() default false;

        /** Throw instead of doing nothing; use when silently skipping the call would corrupt state. */
        boolean fail() default false;

        /** What to use instead, shown in the build report and in the exception message. */
        String replacement() default "";

        @Documented
        @Retention(RetentionPolicy.CLASS)
        @Target(ElementType.TYPE)
        @interface List {
            Removed[] value();
        }
    }
}
