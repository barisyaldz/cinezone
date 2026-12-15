import { Line } from 'react-chartjs-2'
import { Chart as ChartJS, CategoryScale, LinearScale, PointElement, LineElement, Title, Tooltip, Filler, Legend } from 'chart.js'

ChartJS.register(CategoryScale, LinearScale, PointElement, LineElement, Title, Tooltip, Filler, Legend)

export default function StatsLineChart({ labels, datasets, title = '' }) {
  const chartData = {
    labels,
    datasets: datasets.map((d, i) => ({
      ...d,
      fill: true,
      tension: 0.4,
      borderColor: i === 0 ? '#7928ca' : '#a78bfa',
      backgroundColor: i === 0 ? 'rgba(121,40,202,.12)' : 'rgba(167,139,250,.12)',
      pointBackgroundColor: i === 0 ? '#7928ca' : '#a78bfa',
      pointBorderColor: '#1a1a2e',
      pointRadius: 4,
    })),
  }
  const options = {
    responsive: true,
    plugins: {
      legend: { labels: { color: '#8892aa', font: { size: 12 } } },
      title: title ? { display: true, text: title, color: '#e2e8f0', font: { size: 14, weight: '700' } } : { display: false },
    },
    scales: {
      x: { ticks: { color: '#8892aa' }, grid: { color: '#2d2d5e' } },
      y: { ticks: { color: '#8892aa' }, grid: { color: '#2d2d5e' } },
    },
  }
  return <Line data={chartData} options={options} />
}
