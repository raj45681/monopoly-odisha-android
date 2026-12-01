package io.github.raj45681.monopolyodisha;

final class Palette {
    static final int NIGHT = 0xff121a26;
    static final int GOLD = 0xffebbd78;
    static final int INK = 0xff1b2330;

    final int background;
    final int surface;
    final int raised;
    final int border;
    final int text;
    final int muted;
    final int accent;
    final int accentText;
    final int selected;
    final int error;

    Palette(boolean dark) {
        background = dark ? NIGHT : 0xfff5efe3;
        surface = dark ? 0xff192531 : 0xfffffbf2;
        raised = dark ? 0xff21303e : 0xffeee5d4;
        border = dark ? 0xff3c4a57 : 0xffcabda8;
        text = dark ? 0xfff9eddb : INK;
        muted = dark ? 0xffb7c5cd : 0xff5d5d59;
        accent = dark ? GOLD : 0xff79511a;
        accentText = dark ? INK : 0xfffffbf2;
        selected = dark ? 0xff362e27 : 0xffebdbc1;
        error = dark ? 0xffffb3a6 : 0xff9b2e25;
    }
}
