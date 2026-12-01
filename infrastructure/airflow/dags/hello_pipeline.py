from airflow import DAG
from airflow.operators.python import PythonOperator
from datetime import datetime


def say_hello():
    print("Hello from Airflow")


with DAG(
    dag_id="hello_pipeline",
    start_date=datetime(2026, 1, 1),
    schedule=None,
    catchup=False,
) as dag:

    hello = PythonOperator(
        task_id="hello",
        python_callable=say_hello,
    )

    hello