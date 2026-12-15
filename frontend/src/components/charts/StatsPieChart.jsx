import { Doughnut } from 'react-chartjs-2'
import { Chart as ChartJS, ArcElement, Tooltip, Legend } from 'chart.js'

ChartJS.register(ArcElement, Tooltip, Legend)

export default function StatsPieChart({ labels, values, title = '' }) {
  const chartData = {
    labels,
    datasets: [{
      data: values,
      backgroundColor: [
        'rgba(121,40,202,.85)', 'rgba(167,139,250,.85)', 'rgba(59,130,246,.85)',
        'rgba(16,185,129,.85)', 'rgba(245,158,11,.85)', 'rgba(239,68,68,.85)',
      ],
      borderColor: '#1a1a2e',
      borderWidth: 3,
    }],
  }
  const options = {
    responsive: true,
    cutout: '65%',
    plugins: {
      legend: {
        position: 'bottom',
        labels: { color: '#8892aa', padding: 16, font: { size: 12 } },
      },
      title: title ? { display: true, text: title, color: '#e2e8f0', font: { size: 14, weight: '700' } } : { display: false },
    },
  }
  return <Doughnut data={chartData} options={options} />
}
