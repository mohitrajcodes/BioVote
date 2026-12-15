(function () {
  const PALETTE = ['#323D32', '#A1553D', '#2F5E3A', '#A68240', '#687366', '#9C3833'];

  window.BioVoteCharts = {
    renderBarChart: function (canvasId, labels, values, datasetLabel) {
      const canvas = document.getElementById(canvasId);
      if (!canvas) return;
      if (window.Chart) {
        new window.Chart(canvas.getContext('2d'), {
          type: 'bar',
          data: {
            labels: labels,
            datasets: [{
              label: datasetLabel || 'Votes',
              data: values,
              backgroundColor: labels.map((_, idx) => PALETTE[idx % PALETTE.length]),
              borderRadius: 6
            }]
          },
          options: {
            responsive: true,
            plugins: { legend: { display: false } },
            scales: {
              y: { beginAtZero: true, ticks: { precision: 0 } }
            }
          }
        });
        return;
      }
      // Clean offline Canvas fallback if Chart.js CDN is unreachable
      drawFallbackBarChart(canvas, labels, values);
    },

    renderDoughnutChart: function (canvasId, labels, values) {
      const canvas = document.getElementById(canvasId);
      if (!canvas) return;
      if (window.Chart) {
        new window.Chart(canvas.getContext('2d'), {
          type: 'doughnut',
          data: {
            labels: labels,
            datasets: [{
              data: values,
              backgroundColor: labels.map((_, idx) => PALETTE[idx % PALETTE.length]),
              borderWidth: 2
            }]
          },
          options: {
            responsive: true,
            plugins: { legend: { position: 'bottom' } }
          }
        });
        return;
      }
      drawFallbackBarChart(canvas, labels, values);
    }
  };

  function drawFallbackBarChart(canvas, labels, values) {
    const ctx = canvas.getContext('2d');
    const w = canvas.width = canvas.parentElement ? canvas.parentElement.clientWidth : 480;
    const h = canvas.height = 240;
    ctx.clearRect(0, 0, w, h);
    if (!labels || labels.length === 0) return;

    const maxVal = Math.max(1, ...values);
    const padLeft = 40;
    const padBottom = 42;
    const plotW = w - padLeft - 20;
    const plotH = h - padBottom - 20;
    const barW = Math.max(24, (plotW / labels.length) * 0.55);
    const step = plotW / labels.length;

    ctx.strokeStyle = '#5E645C';
    ctx.beginPath();
    ctx.moveTo(padLeft, 15);
    ctx.lineTo(padLeft, 15 + plotH);
    ctx.lineTo(padLeft + plotW, 15 + plotH);
    ctx.stroke();

    labels.forEach((lbl, i) => {
      const val = values[i] || 0;
      const barH = (val / maxVal) * (plotH - 15);
      const x = padLeft + i * step + (step - barW) / 2;
      const y = 15 + plotH - barH;
      ctx.fillStyle = PALETTE[i % PALETTE.length];
      ctx.fillRect(x, y, barW, barH);
      ctx.fillStyle = '#222622';
      ctx.font = '12px sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText(String(val), x + barW / 2, y - 5);
      ctx.fillText(lbl.slice(0, 14), x + barW / 2, 15 + plotH + 18);
    });
  }
})();
