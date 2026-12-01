package io.github.raj45681.monopolyodisha;

final class Palette {
    static final int CREAM = 0xfffff4d8;
    static final int RUST = 0xffa53825;

    final int background;
    final int surface;
    final int raised;
    final int border;
    final int text;
    final int muted;
    final int accent;
    final int selected;
    final int error;
    final int wordmark;
    final int doodleInk;
    final int buttonEdge;

    Palette(boolean dark) {
        background = dark ? 0xff172e27 : 0xfff8ebcf;
        surface = dark ? 0xff264338 : 0xfffff7e2;
        raised = dark ? 0xff345247 : 0xffe8dec1;
        border = dark ? 0xff6a8776 : 0xff455c48;
        text = dark ? CREAM : 0xff182f25;
        muted = dark ? 0xffc1d6c5 : 0xff4d5c4d;
        accent = dark ? 0xfff1d391 : 0xff28593f;
        selected = dark ? 0xff3b5745 : 0xffdfebce;
        error = dark ? 0xffffb9ae : 0xff9c261a;
        wordmark = dark ? 0xffffd889 : RUST;
        doodleInk = dark ? 0xffadceb0 : 0xff437359;
        buttonEdge = dark ? 0xff0e201a : 0xff283e30;
    }
}
