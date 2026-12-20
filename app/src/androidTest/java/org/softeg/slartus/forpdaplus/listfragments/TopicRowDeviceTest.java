package org.softeg.slartus.forpdaplus.listfragments;

import android.graphics.drawable.ColorDrawable;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.softeg.slartus.forpdaapi.Topic;
import org.softeg.slartus.forpdaplus.R;
import org.softeg.slartus.forpdaplus.listfragments.adapters.ListAdapter;

import java.util.ArrayList;

import static org.junit.Assert.*;

public class TopicRowDeviceTest {
    @Test
    public void readAndUnreadRowsDifferInBothThemes() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            for (int theme : new int[]{R.style.MainBlueLight, R.style.MainBlueDark}) {
                ContextThemeWrapper context = new ContextThemeWrapper(
                        InstrumentationRegistry.getInstrumentation().getTargetContext(), theme);
                Topic read = new Topic("1", "Read topic");
                Topic unread = new Topic("2", "Unread topic");
                unread.setIsNew(true);
                ArrayList<Topic> items = new ArrayList<>();
                items.add(read);
                items.add(unread);
                ListAdapter adapter = new ListAdapter(context, items, true);
                FrameLayout parent = new FrameLayout(context);
                View readRow = adapter.getView(0, null, parent);
                View unreadRow = adapter.getView(1, null, parent);
                TextView readTitle = readRow.findViewById(R.id.txtMain);
                TextView unreadTitle = unreadRow.findViewById(R.id.txtMain);
                assertNotEquals(readTitle.getCurrentTextColor(), unreadTitle.getCurrentTextColor());
                assertFalse(readTitle.getTypeface().isBold());
                assertTrue(unreadTitle.getTypeface().isBold());
                assertEquals(View.INVISIBLE, readRow.findViewById(R.id.imgFlag).getVisibility());
                assertEquals(View.VISIBLE, unreadRow.findViewById(R.id.imgFlag).getVisibility());
                assertNotEquals(((ColorDrawable) readRow.getBackground()).getColor(),
                        ((ColorDrawable) unreadRow.getBackground()).getColor());
            }
        });
    }
}
