package com.wish.client.color;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class ComponentTargetIndex {

    static final ComponentTargetIndex EMPTY = compile(List.of());

    private final int[] rootAscii;
    private final char[][] edgeChars;
    private final int[][] edgeNext;
    private final int[] fail;
    private final boolean[] accepting;
    private final int minPatternLen;

    private ComponentTargetIndex(
            int[] rootAscii,
            char[][] edgeChars,
            int[][] edgeNext,
            int[] fail,
            boolean[] accepting,
            int minPatternLen
    ) {
        this.rootAscii = rootAscii;
        this.edgeChars = edgeChars;
        this.edgeNext = edgeNext;
        this.fail = fail;
        this.accepting = accepting;
        this.minPatternLen = minPatternLen;
    }

    static ComponentTargetIndex compile(List<String> targets) {
        List<int[]> tempNextAscii = new ArrayList<>();
        List<List<Character>> tempNonAsciiChars = new ArrayList<>();
        List<List<Integer>> tempNonAsciiNext = new ArrayList<>();
        List<Boolean> tempAccept = new ArrayList<>();
        addState(tempNextAscii, tempNonAsciiChars, tempNonAsciiNext, tempAccept);

        int minLen = Integer.MAX_VALUE;
        if (targets != null) {
            for (String target : targets) {
                if (target == null || target.isEmpty()) {
                    continue;
                }
                if (target.length() < minLen) {
                    minLen = target.length();
                }
                int state = 0;
                for (int i = 0; i < target.length(); i++) {
                    char ch = foldChar(target.charAt(i));
                    int next = getTransition(state, ch, tempNextAscii, tempNonAsciiChars, tempNonAsciiNext);
                    if (next == -1) {
                        next = addState(tempNextAscii, tempNonAsciiChars, tempNonAsciiNext, tempAccept);
                        putTransition(state, ch, next, tempNextAscii, tempNonAsciiChars, tempNonAsciiNext);
                    }
                    state = next;
                }
                tempAccept.set(state, Boolean.TRUE);
            }
        }

        int numStates = tempAccept.size();
        int[] failArr = new int[numStates];
        boolean[] acceptArr = new boolean[numStates];
        for (int s = 0; s < numStates; s++) {
            acceptArr[s] = tempAccept.get(s);
        }

        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int[] rootAsciiArr = tempNextAscii.get(0).clone();
        for (int c = 0; c < 128; c++) {
            int child = rootAsciiArr[c];
            if (child > 0) {
                failArr[child] = 0;
                queue.add(child);
            } else {
                rootAsciiArr[c] = 0;
            }
        }
        List<Character> rootNonChars = tempNonAsciiChars.get(0);
        List<Integer> rootNonNext = tempNonAsciiNext.get(0);
        for (int k = 0; k < rootNonChars.size(); k++) {
            int child = rootNonNext.get(k);
            failArr[child] = 0;
            queue.add(child);
        }

        while (!queue.isEmpty()) {
            int u = queue.poll();
            int[] uAscii = tempNextAscii.get(u);
            for (int c = 0; c < 128; c++) {
                int v = uAscii[c];
                if (v >= 0) {
                    int f = failArr[u];
                    while (f != 0 && getTransition(f, (char) c, tempNextAscii, tempNonAsciiChars, tempNonAsciiNext) == -1) {
                        f = failArr[f];
                    }
                    int fNext = f == 0
                            ? rootAsciiArr[c]
                            : Math.max(0, getTransition(f, (char) c, tempNextAscii, tempNonAsciiChars, tempNonAsciiNext));
                    failArr[v] = fNext;
                    acceptArr[v] |= acceptArr[fNext];
                    queue.add(v);
                }
            }
            List<Character> uChars = tempNonAsciiChars.get(u);
            List<Integer> uNext = tempNonAsciiNext.get(u);
            for (int k = 0; k < uChars.size(); k++) {
                char ch = uChars.get(k);
                int v = uNext.get(k);
                int f = failArr[u];
                while (f != 0 && getTransition(f, ch, tempNextAscii, tempNonAsciiChars, tempNonAsciiNext) == -1) {
                    f = failArr[f];
                }
                int fNext = Math.max(0, getTransition(f, ch, tempNextAscii, tempNonAsciiChars, tempNonAsciiNext));
                failArr[v] = fNext;
                acceptArr[v] |= acceptArr[fNext];
                queue.add(v);
            }
        }

        char[][] frozenChars = new char[numStates][];
        int[][] frozenNext = new int[numStates][];
        for (int s = 0; s < numStates; s++) {
            int asciiCount = 0;
            int[] sAscii = tempNextAscii.get(s);
            if (s > 0) {
                for (int c = 0; c < 128; c++) {
                    if (sAscii[c] >= 0) {
                        asciiCount++;
                    }
                }
            }
            List<Character> nonChars = tempNonAsciiChars.get(s);
            List<Integer> nonNext = tempNonAsciiNext.get(s);
            int totalEdges = asciiCount + nonChars.size();
            char[] eChars = new char[totalEdges];
            int[] eNext = new int[totalEdges];
            int pos = 0;
            if (s > 0) {
                for (int c = 0; c < 128; c++) {
                    if (sAscii[c] >= 0) {
                        eChars[pos] = (char) c;
                        eNext[pos] = sAscii[c];
                        pos++;
                    }
                }
            }
            for (int k = 0; k < nonChars.size(); k++) {
                eChars[pos] = nonChars.get(k);
                eNext[pos] = nonNext.get(k);
                pos++;
            }
            frozenChars[s] = eChars;
            frozenNext[s] = eNext;
        }

        return new ComponentTargetIndex(rootAsciiArr, frozenChars, frozenNext, failArr, acceptArr, minLen);
    }

    boolean mightMatchAnyTargetOrTag(Component component, boolean checkTabBadges, FontDescription badgeFont) {
        if (component == null) {
            return false;
        }
        int endState = scanNode(component, 0, checkTabBadges, badgeFont);
        return endState == -1;
    }

    private int scanNode(Component comp, int state, boolean checkTabBadges, FontDescription badgeFont) {
        if (comp == null || "wish:tab".equals(comp.getStyle().getInsertion())) {
            return 0;
        }
        if (checkTabBadges && badgeFont != null && badgeFont.equals(comp.getStyle().getFont())) {
            return -1;
        }

        ComponentContents contents = comp.getContents();
        if (contents instanceof PlainTextContents plain) {
            state = scanString(plain.text(), state);
            if (state == -1) {
                return -1;
            }
        } else if (contents instanceof TranslatableContents trans) {
            Object[] args = trans.getArgs();
            for (int i = 0; i < args.length; i++) {
                Object arg = args[i];
                if (arg instanceof Component argComp) {
                    if (scanNode(argComp, 0, checkTabBadges, badgeFont) == -1) {
                        return -1;
                    }
                } else if (arg instanceof String argStr) {
                    if (scanString(argStr, 0) == -1) {
                        return -1;
                    }
                }
            }
            state = 0;
        } else {
            state = 0;
        }

        List<Component> siblings = comp.getSiblings();
        for (int i = 0, n = siblings.size(); i < n; i++) {
            state = scanNode(siblings.get(i), state, checkTabBadges, badgeFont);
            if (state == -1) {
                return -1;
            }
        }
        return state;
    }

    private int scanString(String raw, int state) {
        if (raw == null || raw.isEmpty()) {
            return state;
        }
        int len = raw.length();
        if (raw.indexOf('<') != -1) {
            return -1;
        }
        if (minPatternLen == Integer.MAX_VALUE) {
            return 0;
        }
        int[] root = this.rootAscii;
        boolean[] accept = this.accepting;
        int i = 0;
        while (i < len) {
            char c = raw.charAt(i);
            if (c == '\u00A7' && i + 1 < len) {
                i += 2;
                continue;
            }
            char folded = foldChar(c);
            if (state == 0) {
                state = (folded < 128) ? root[folded] : findNonRootEdge(0, folded);
            } else {
                state = stepFromNonZero(state, folded);
            }
            if (accept[state]) {
                return -1;
            }
            i++;
        }
        return state;
    }

    private int stepFromNonZero(int state, char folded) {
        while (state != 0) {
            int next = findNonRootEdge(state, folded);
            if (next >= 0) {
                return next;
            }
            state = fail[state];
        }
        return (folded < 128) ? rootAscii[folded] : Math.max(0, findNonRootEdge(0, folded));
    }

    private int findNonRootEdge(int state, char folded) {
        char[] chars = edgeChars[state];
        for (int i = 0; i < chars.length; i++) {
            if (chars[i] == folded) {
                return edgeNext[state][i];
            }
        }
        return state == 0 ? 0 : -1;
    }

    private static int addState(
            List<int[]> nextAscii,
            List<List<Character>> nonChars,
            List<List<Integer>> nonNext,
            List<Boolean> accept
    ) {
        int[] ascii = new int[128];
        Arrays.fill(ascii, -1);
        nextAscii.add(ascii);
        nonChars.add(new ArrayList<>(0));
        nonNext.add(new ArrayList<>(0));
        accept.add(Boolean.FALSE);
        return accept.size() - 1;
    }

    private static int getTransition(
            int state,
            char ch,
            List<int[]> nextAscii,
            List<List<Character>> nonChars,
            List<List<Integer>> nonNext
    ) {
        if (ch < 128) {
            return nextAscii.get(state)[ch];
        }
        List<Character> chars = nonChars.get(state);
        for (int i = 0; i < chars.size(); i++) {
            if (chars.get(i) == ch) {
                return nonNext.get(state).get(i);
            }
        }
        return -1;
    }

    private static void putTransition(
            int state,
            char ch,
            int targetState,
            List<int[]> nextAscii,
            List<List<Character>> nonChars,
            List<List<Integer>> nonNext
    ) {
        if (ch < 128) {
            nextAscii.get(state)[ch] = targetState;
            return;
        }
        nonChars.get(state).add(ch);
        nonNext.get(state).add(targetState);
    }

    static char foldChar(char c) {
        if (c >= 'A' && c <= 'Z') {
            return (char) (c + 32);
        }
        return c < 128 ? c : Character.toLowerCase(c);
    }
}
