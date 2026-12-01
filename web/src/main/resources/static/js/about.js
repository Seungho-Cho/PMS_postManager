// 동호회 소개: 현황 카드 중 모델러 수·작품 수만 공개 API로 채운다 (실패하면 '-' 그대로)
PortfolioApi.listModelers()
    .then((list) => { document.getElementById('modelerCount').textContent = list.length; })
    .catch(() => {});

PortfolioApi.listAllWorks({}, 0)
    .then((res) => { document.getElementById('workCount').textContent = res.totalCount; })
    .catch(() => {});
