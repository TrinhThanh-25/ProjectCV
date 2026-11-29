import json
from pathlib import Path
from types import SimpleNamespace

import pytest

from collector.config import load_settings
from collector.reports import audit_tiki_privacy, validate
from collector.sources.tiki.source import TikiSource
from collector.sources.tiki.privacy import review_image
from collector.storage.review_users import ReviewUsers
from collector.util.errors import CollectorPaused
from test_tiki import catalog_page, URL, ROOT
from test_runner import fixture_runner


def review_html(product_id=500, *, empty=False, last_page=2):
    html = catalog_page(product_id)
    data = json.loads(html.split('<script id="__NEXT_DATA__" type="application/json">')[1].split('</script>')[0])
    row = {'id': 9001, 'product_id': product_id, 'status': 'approved', 'rating': 5,
           'title': 'Good product', 'content': 'Good quality\nEmail: private@example.test', 'created_at': 1700000000,
           'created_by': {'name':'Public Label', 'email':'PRIVATE_EMAIL', 'avatar_url':'https://salt.tikicdn.com/ts/avatar/private.jpg', 'region':'PRIVATE_ADDRESS', 'purchased_at':123},
           'images':[{'full_path':'https://salt.tikicdn.com/ts/review/photo.jpg','status':'approved'}, {'full_path':'https://salt.tikicdn.com/ts/avatar/private.jpg'}]}
    data['props']['initialState']['productv2']['reviewData'] = {'response': {'data': [] if empty else [row], 'paging': {'current_page':1,'last_page':last_page,'total':0 if empty else 6}}, 'request':{'access_token':'PRIVATE_TOKEN'}}
    return '<script id="__NEXT_DATA__" type="application/json">'+json.dumps(data)+'</script>'


def test_review_allowlist_media_and_product_scope():
    settings=load_settings(ROOT/'config/tiki.yaml')
    source=TikiSource(settings.sources['tiki'],ROOT/'config/selectors/tiki.yaml')
    result=source.review_page(review_html(),URL)
    assert result.available and len(result.entries)==1
    record=result.entries[0][1]
    assert record['reviewerDisplayName']=='Public Label' and record['comment']=='Good quality'
    assert record['sourceId']=='500:9001' and len(record['images'])==1
    assert 'PRIVATE' not in json.dumps(result.entries)
    assert not source.review_page(review_html(999),URL).entries
    assert not review_image('https://salt.tikicdn.com/ts/avatar/private.jpg',URL,['tikicdn.com'])


async def test_review_backfill_preserves_catalog_and_resumes_without_duplicate_images_or_users(tmp_path):
    runner,_,page=await fixture_runner(tmp_path)
    source=TikiSource(runner.settings.sources['tiki'],ROOT/'config/selectors/tiki.yaml')
    runner.settings.privacy.collect_reviewer_names=True
    for kind,raw,record in source.fetch_catalog(catalog_page(),URL):
        await runner._persist(source,kind,raw,record)
    before={k:v for k,v in [(r['kind'],r['count']) for r in runner.state.counts()]}
    runner._enqueue_review_backfill('tiki')
    job=runner.state.claim_review('tiki')
    navigations=[]
    async def navigate(page,url,source):
        navigations.append(url)
        page.url=url
        return review_html(),None
    runner._navigate=navigate
    await runner._collect_reviews(page,source,job)
    assert runner.state.db.execute("SELECT coverage FROM review_jobs").fetchone()[0]=='PARTIAL'
    assert runner.state.db.execute('SELECT COUNT(*) FROM review_users').fetchone()[0]==1
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='reviews'").fetchone()[0]==1
    for kind,count in before.items():
        assert runner.state.db.execute('SELECT COUNT(*) FROM records WHERE kind=?',(kind,)).fetchone()[0]==count
    images=runner.images.db.execute('SELECT COUNT(*) FROM images').fetchone()[0]
    await runner._collect_reviews(page,source,job)
    assert runner.images.db.execute('SELECT COUNT(*) FROM images').fetchone()[0]==images
    assert runner.state.db.execute('SELECT COUNT(*) FROM review_users').fetchone()[0]==1
    assert validate(tmp_path)['valid']
    assert audit_tiki_privacy(tmp_path)['valid']
    assert all(url==URL for url in navigations)
    user=json.loads(next((tmp_path/'synthetic/review_users').glob('*.jsonl')).read_text())
    assert user['dataOrigin']=='SYNTHETIC' and not user['isRealAccount'] and user['profileImageUrl'] is None
    await runner.close()


async def test_review_interruption_keeps_pending_job_and_empty_review_is_complete(tmp_path):
    runner,_,page=await fixture_runner(tmp_path)
    source=TikiSource(runner.settings.sources['tiki'],ROOT/'config/selectors/tiki.yaml')
    runner.state.enqueue_review('tiki','500',URL)
    async def interrupted(*args):
        raise CollectorPaused('MANUAL_ACTION_REQUIRED')
    runner._navigate=interrupted
    job={'product_id':'500','url':URL}
    with pytest.raises(CollectorPaused):
        await runner._collect_reviews(page,source,job)
    assert runner.state.db.execute('SELECT status FROM review_jobs').fetchone()[0]=='PENDING'
    page.url=URL
    await runner._collect_reviews(page,source,job,review_html(empty=True))
    assert tuple(runner.state.db.execute('SELECT status,coverage FROM review_jobs').fetchone())==('COMPLETED','COMPLETE')
    await runner.close()


async def test_total_product_stop_uses_existing_records_and_keeps_unvisited_frontier(tmp_path):
    runner,source,page=await fixture_runner(tmp_path)
    runner.settings.crawl.stop_at_product_target=True
    runner.settings.targets={'products':2,'shops':2000,'variants':150000}
    for i in range(1,4):
        runner.state.enqueue('shopee',f'https://shopee.vn/product/100/{i}','product')
    await runner._source(page,source,None,None)
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='products'").fetchone()[0]==2
    assert runner.state.db.execute("SELECT status FROM source_state").fetchone()[0]=='TARGET_REACHED'
    assert runner.state.db.execute("SELECT COUNT(*) FROM queue WHERE kind='product' AND status='PENDING'").fetchone()[0]==1
    await runner._source(page,source,None,None)
    assert runner.state.db.execute("SELECT COUNT(*) FROM records WHERE kind='products'").fetchone()[0]==2
    await runner.close()


async def test_new_product_reviews_reuse_one_navigation(tmp_path):
    runner,_,page=await fixture_runner(tmp_path)
    source=TikiSource(runner.settings.sources['tiki'],ROOT/'config/selectors/tiki.yaml')
    runner.settings.crawl.collect_reviews=True
    runner.settings.privacy.collect_reviewer_names=True
    runner.state.enqueue('tiki',URL,'product')
    calls=[]
    async def navigate(page,url,source):
        calls.append(url)
        page.url=url
        return review_html(),None
    runner._navigate=navigate
    await runner._source(page,source,1,None)
    assert calls==[URL]
    assert runner.state.exists('tiki','products','500')
    assert runner.state.exists('tiki','reviews','500:9001')
    assert runner.state.db.execute('SELECT COUNT(*) FROM review_users').fetchone()[0]==1
    await runner.close()


async def test_masked_aliases_are_not_merged_and_uncommitted_user_tail_recovers(tmp_path):
    runner,_,_=await fixture_runner(tmp_path)
    one={'sourceId':'500:1','reviewerDisplayName':'a*****b'}
    two={'sourceId':'500:2','reviewerDisplayName':'a*****b'}
    first=runner.review_users.ensure('tiki',one)
    second=runner.review_users.ensure('tiki',two)
    assert first!=second
    assert runner.review_users.ensure('tiki',one)==first
    path=next((tmp_path/'synthetic/review_users').glob('*.jsonl'))
    expected=path.stat().st_size
    with path.open('ab') as stream:
        stream.write(b'{"uncommitted":true}\n')
    runner.store.recover()
    assert path.stat().st_size==expected
    assert runner.state.db.execute('SELECT COUNT(*) FROM review_users').fetchone()[0]==2
    await runner.close()
