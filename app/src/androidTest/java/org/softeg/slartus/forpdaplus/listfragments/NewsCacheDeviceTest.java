package org.softeg.slartus.forpdaplus.listfragments;

import org.junit.Test;
import org.softeg.slartus.forpdaapi.News;
import org.softeg.slartus.forpdaplus.listfragments.news.NewsListFragment;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import io.paperdb.Paper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NewsCacheDeviceTest {
    @Test
    public void displayedNewsIsSavedAndRestored() throws Exception {
        String key = "test-news-" + UUID.randomUUID();
        News news = new News();
        news.setId("https://4pda.to/test/");
        news.setTitle("Cached news");
        ArrayList<News> page = new ArrayList<>();
        page.add(news);
        AtomicReference<BaseTaskListFragment> owner = new AtomicReference<>();
        try {
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                BaseTaskListFragment fragment = new NewsListFragment() {
                    @Override
                    protected String getCacheKey() {
                        return key;
                    }
                };
                owner.set(fragment);
                fragment.mLoadResultList = page;
                fragment.deliveryResult(true);
                assertEquals(1, fragment.getMData().size());
                fragment.saveCache();
            });
            for (int attempt = 0; attempt < 50 && !Paper.book().contains(key); attempt++) Thread.sleep(100);
            assertTrue(Paper.book().contains(key));
            BaseTaskListFragment fragment = owner.get();
            fragment.getMData().clear();
            fragment.loadCache();
            assertEquals(1, fragment.mCacheList.size());
            assertEquals("Cached news", fragment.mCacheList.get(0).getMain().toString());
        } finally {
            Paper.book().delete(key);
        }
    }
}
